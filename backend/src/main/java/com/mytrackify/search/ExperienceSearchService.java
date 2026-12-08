package com.mytrackify.search;

import com.mytrackify.dto.response.StudentViews.FacetValue;
import com.mytrackify.dto.response.StudentViews.SearchQuery;
import com.mytrackify.dto.response.StudentViews.SearchResult;
import com.mytrackify.entity.Company;
import com.mytrackify.entity.InterviewExperience;
import com.mytrackify.repository.CompanyRepository;
import com.mytrackify.repository.InterviewExperienceRepository;
import com.mytrackify.service.InsightsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Experience search with facets (topic, round type, company, difficulty, outcome).
 * Uses Elasticsearch when app.search.engine=elasticsearch and the index is ready; otherwise, or if
 * Elasticsearch fails, the same query runs over the database so search never goes down with it.
 * Either way the engine only ranks ids; the results themselves are always read from the database.
 */
@Service
@Slf4j
public class ExperienceSearchService {

    static final List<String> FACETS = List.of("topic", "roundType", "company", "difficulty", "outcome");

    private final InterviewExperienceRepository experienceRepository;
    private final CompanyRepository companyRepository;
    private final InsightsService insightsService;
    private final ElasticExperienceIndex elastic;

    public ExperienceSearchService(InterviewExperienceRepository experienceRepository,
                                   CompanyRepository companyRepository, InsightsService insightsService,
                                   ElasticExperienceIndex elastic) {
        this.experienceRepository = experienceRepository;
        this.companyRepository = companyRepository;
        this.insightsService = insightsService;
        this.elastic = elastic;
    }

    @Transactional(readOnly = true)
    public SearchResult search(Long studentId, SearchQuery query) {
        SearchPage page = null;
        String engine = "database";
        if (elastic.isReady()) {
            try {
                page = elastic.search(query);
                engine = "elasticsearch";
            } catch (Exception e) {
                log.warn("Elasticsearch search failed, using the database: {}", e.getMessage());
            }
        }
        if (page == null) {
            page = searchDocs(experienceRepository.findAllVisible().stream().map(SearchDoc::of).toList(), query);
        }

        Map<Long, InterviewExperience> byId = experienceRepository.findAllWithContextByIdIn(page.ids()).stream()
                .collect(Collectors.toMap(InterviewExperience::getId, Function.identity()));
        List<InterviewExperience> ordered = page.ids().stream().map(byId::get).filter(Objects::nonNull).toList();
        return new SearchResult(insightsService.toViews(studentId, ordered), page.total(), query.page(), query.size(),
                label(page.facets()), engine);
    }

    /** The database engine: filter, AND-match every query word, rank by matches then recency, count facets. */
    static SearchPage searchDocs(List<SearchDoc> docs, SearchQuery q) {
        List<String> words = q.q() == null ? List.of()
                : Arrays.stream(q.q().toLowerCase(Locale.ROOT).split("\\W+")).filter(w -> !w.isBlank()).toList();

        Map<SearchDoc, Integer> scored = new HashMap<>();
        for (SearchDoc d : docs) {
            if (!matchesFilters(d, q)) continue;
            int score = 0;
            if (!words.isEmpty()) {
                String hay = haystack(d);
                for (String w : words) {
                    int hits = occurrences(hay, w);
                    if (hits == 0) { score = -1; break; }
                    score += hits;
                }
            }
            if (score >= 0) scored.put(d, score);
        }

        List<SearchDoc> ranked = scored.keySet().stream()
                .sorted(Comparator.comparing((SearchDoc d) -> scored.get(d)).reversed()
                        .thenComparing(d -> d.createdAt() == null ? "" : d.createdAt(), Comparator.reverseOrder())
                        .thenComparing(SearchDoc::id, Comparator.reverseOrder()))
                .toList();

        Map<String, Map<String, Long>> facets = new LinkedHashMap<>();
        FACETS.forEach(f -> facets.put(f, new HashMap<>()));
        for (SearchDoc d : ranked) {
            d.topics().forEach(t -> facets.get("topic").merge(t, 1L, Long::sum));
            if (d.roundType() != null) facets.get("roundType").merge(d.roundType(), 1L, Long::sum);
            facets.get("company").merge(String.valueOf(d.companyId()), 1L, Long::sum);
            if (d.difficulty() != null) facets.get("difficulty").merge(String.valueOf(d.difficulty()), 1L, Long::sum);
            if (d.outcome() != null) facets.get("outcome").merge(d.outcome(), 1L, Long::sum);
        }

        List<Long> pageIds = ranked.stream().skip((long) q.page() * q.size()).limit(q.size()).map(SearchDoc::id).toList();
        return new SearchPage(pageIds, ranked.size(), facets);
    }

    private static boolean matchesFilters(SearchDoc d, SearchQuery q) {
        return (q.topics().isEmpty() || d.topics().containsAll(q.topics()))
                && (q.roundType() == null || q.roundType().equals(d.roundType()))
                && (q.companyId() == null || q.companyId().equals(d.companyId()))
                && (q.outcome() == null || q.outcome().equals(d.outcome()))
                && (q.difficulty() == null || q.difficulty().equals(d.difficulty()));
    }

    private static String haystack(SearchDoc d) {
        return String.join(" ", Objects.toString(d.questions(), ""), Objects.toString(d.tips(), ""),
                Objects.toString(d.companyName(), ""), Objects.toString(d.roundType(), ""),
                String.join(" ", d.topics())).toLowerCase(Locale.ROOT);
    }

    private static int occurrences(String hay, String word) {
        int n = 0;
        for (int i = hay.indexOf(word); i >= 0; i = hay.indexOf(word, i + word.length())) n++;
        return n;
    }

    /** Raw counts → labelled values, biggest first (difficulty in 1-5 order). */
    private Map<String, List<FacetValue>> label(Map<String, Map<String, Long>> raw) {
        Map<String, String> companyNames = companyRepository.findAllById(raw.getOrDefault("company", Map.of())
                        .keySet().stream().map(Long::valueOf).toList()).stream()
                .collect(Collectors.toMap(c -> String.valueOf(c.getId()), Company::getName));
        Map<String, List<FacetValue>> out = new LinkedHashMap<>();
        raw.forEach((facet, counts) -> {
            Comparator<FacetValue> order = "difficulty".equals(facet)
                    ? Comparator.comparing(FacetValue::value)
                    : Comparator.comparingLong(FacetValue::count).reversed().thenComparing(FacetValue::label);
            out.put(facet, counts.entrySet().stream()
                    .map(e -> new FacetValue(e.getKey(), switch (facet) {
                        case "company" -> companyNames.getOrDefault(e.getKey(), "Company " + e.getKey());
                        case "difficulty" -> e.getKey() + "/5";
                        default -> e.getKey();
                    }, e.getValue()))
                    .sorted(order).toList());
        });
        return out;
    }
}
