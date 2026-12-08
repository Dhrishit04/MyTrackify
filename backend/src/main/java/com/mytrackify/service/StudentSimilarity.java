package com.mytrackify.service;

import com.mytrackify.entity.Student;
import com.mytrackify.repository.StudentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * "Students like you": nearest neighbours by cosine similarity of {@link InsightsService#features}.
 * On Postgres the ranking runs in the database with pgvector (students.feature_vec, V3 migration);
 * elsewhere (the H2 dev profile, tests) it runs in memory with the same maths.
 */
@Component
@Slf4j
public class StudentSimilarity {

    private final NamedParameterJdbcTemplate jdbc;
    private final StudentRepository studentRepository;
    private final boolean pgvector;

    public StudentSimilarity(NamedParameterJdbcTemplate jdbc, StudentRepository studentRepository,
                             @Value("${app.knn.pgvector:false}") boolean pgvector) {
        this.jdbc = jdbc;
        this.studentRepository = studentRepository;
        this.pgvector = pgvector;
    }

    /** Up to k of the candidates, most similar to {@code me} first. */
    public List<Student> nearest(Student me, Collection<Student> candidates, int k) {
        if (candidates.isEmpty()) return List.of();
        double[] mine = InsightsService.features(me);
        if (pgvector && !isZero(mine)) {
            List<Long> ids = jdbc.queryForList(
                    "SELECT id FROM students WHERE id IN (:ids) "
                            + "ORDER BY feature_vec <=> CAST(:v AS vector) NULLS LAST, id LIMIT :k",
                    new MapSqlParameterSource()
                            .addValue("ids", candidates.stream().map(Student::getId).toList())
                            .addValue("v", literal(mine))
                            .addValue("k", k),
                    Long.class);
            var byId = candidates.stream().collect(Collectors.toMap(Student::getId, s -> s, (a, b) -> a));
            return ids.stream().map(byId::get).toList();
        }
        return candidates.stream()
                .sorted(Comparator.comparingDouble(
                        (Student s) -> InsightsService.cosine(mine, InsightsService.features(s))).reversed())
                .limit(k).toList();
    }

    /** Keep the stored vector in step with the profile. No-op without pgvector. */
    public void store(Student s) {
        if (!pgvector) return;
        double[] f = InsightsService.features(s);
        jdbc.update("UPDATE students SET feature_vec = CAST(:v AS vector) WHERE id = :id",
                new MapSqlParameterSource().addValue("v", isZero(f) ? null : literal(f)).addValue("id", s.getId()));
    }

    /** Fill vectors for students created before pgvector, or whose profile changed outside the app. */
    @EventListener(ApplicationReadyEvent.class)
    public void backfill() {
        if (!pgvector) return;
        List<Student> all = studentRepository.findAll();
        all.forEach(this::store);
        log.info("Stored similarity vectors for {} students", all.size());
    }

    static String literal(double[] f) {
        return Arrays.stream(f).mapToObj(Double::toString).collect(Collectors.joining(",", "[", "]"));
    }

    private static boolean isZero(double[] f) {
        return Arrays.stream(f).allMatch(x -> x == 0);
    }
}
