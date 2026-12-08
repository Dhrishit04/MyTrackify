package com.mytrackify.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.Refresh;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.mytrackify.dto.response.StudentViews.SearchQuery;
import com.mytrackify.entity.InterviewExperience;
import com.mytrackify.event.DomainEvents;
import com.mytrackify.repository.InterviewExperienceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The Elasticsearch side of experience search: keeps the "experiences" index in step with the database
 * and answers queries. Everything is a no-op unless app.search.engine=elasticsearch.
 * The database stays the source of truth: a full re-index runs at startup and every 10 minutes, and
 * single experiences are re-synced right after they change.
 */
@Component
@Slf4j
public class ElasticExperienceIndex {

    static final String INDEX = "experiences";

    private final ObjectProvider<ElasticsearchClient> clientProvider;
    private final InterviewExperienceRepository experienceRepository;
    private final boolean enabled;
    private volatile boolean ready;
    /**
     * A full re-index deletes whatever isn't in its snapshot, so a sync that lands mid-way would be undone.
     * Holding one lock makes a sync wait, then apply on top of the finished re-index.
     */
    private final Object writeLock = new Object();

    public ElasticExperienceIndex(ObjectProvider<ElasticsearchClient> clientProvider,
                                  InterviewExperienceRepository experienceRepository,
                                  @Value("${app.search.engine:database}") String engine) {
        this.clientProvider = clientProvider;
        this.experienceRepository = experienceRepository;
        this.enabled = "elasticsearch".equalsIgnoreCase(engine);
    }

    /** True once a full index has succeeded, so queries never hit a half-built index. */
    public boolean isReady() {
        return enabled && ready;
    }

    @Scheduled(initialDelayString = "PT10S", fixedDelayString = "PT10M")
    @Transactional(readOnly = true)
    public void reindexAll() {
        if (!enabled) return;
        synchronized (writeLock) {
            reindexAllLocked();
        }
    }

    private void reindexAllLocked() {
        try {
            ElasticsearchClient es = client();
            ensureIndex(es);
            List<SearchDoc> docs = experienceRepository.findAllVisible().stream().map(SearchDoc::of).toList();
            bulk(es, docs, List.of());
            List<String> keep = docs.stream().map(d -> d.id().toString()).toList();
            // Drop anything indexed earlier that is no longer visible (flagged, merged, deleted)
            es.deleteByQuery(d -> d.index(INDEX).refresh(true)
                    .query(q -> q.bool(bq -> bq.mustNot(mn -> mn.ids(i -> i.values(keep))))));
            if (!ready) log.info("Search index ready: {} experiences in Elasticsearch", docs.size());
            ready = true;
        } catch (Exception e) {
            log.warn("Couldn't (re)build the Elasticsearch index, search uses the database for now: {}", e.getMessage());
        }
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public void onExperiencesChanged(DomainEvents.ExperiencesChanged e) {
        if (!enabled || e.experienceIds().isEmpty()) return;
        synchronized (writeLock) {
            // Checked under the lock: before the first full index there's nothing to patch, and the
            // first full index runs after this change committed, so it already includes it.
            if (ready) syncLocked(e);
        }
    }

    private void syncLocked(DomainEvents.ExperiencesChanged e) {
        try {
            List<InterviewExperience> found = experienceRepository.findAllWithContextByIdIn(e.experienceIds());
            List<SearchDoc> upserts = found.stream().filter(SearchDoc::visible).map(SearchDoc::of).toList();
            Set<Long> keep = upserts.stream().map(SearchDoc::id).collect(Collectors.toSet());
            List<Long> deletes = e.experienceIds().stream().filter(id -> !keep.contains(id)).toList();
            bulk(client(), upserts, deletes);
        } catch (Exception ex) {
            log.warn("Couldn't sync {} experiences to Elasticsearch (next full re-index will): {}",
                    e.experienceIds().size(), ex.getMessage());
        }
    }

    SearchPage search(SearchQuery q) throws IOException {
        List<Query> filters = new ArrayList<>();
        q.topics().forEach(t -> filters.add(term("topics.keyword", FieldValue.of(t))));
        if (q.roundType() != null) filters.add(term("roundType.keyword", FieldValue.of(q.roundType())));
        if (q.companyId() != null) filters.add(term("companyId", FieldValue.of(q.companyId())));
        if (q.outcome() != null) filters.add(term("outcome", FieldValue.of(q.outcome())));
        if (q.difficulty() != null) filters.add(term("difficulty", FieldValue.of(q.difficulty())));
        boolean hasText = q.q() != null && !q.q().isBlank();
        Query text = hasText
                ? Query.of(m -> m.multiMatch(mm -> mm.query(q.q())
                        .fields("questions^2", "tips", "companyName^3", "topics^2", "roundType")
                        .fuzziness("AUTO").operator(Operator.And)))
                : Query.of(m -> m.matchAll(a -> a));

        SearchResponse<Void> r = client().search(s -> {
            s.index(INDEX).from(q.page() * q.size()).size(q.size()).trackTotalHits(t -> t.enabled(true))
                    .source(src -> src.fetch(false))
                    .query(qq -> qq.bool(b -> b.must(text).filter(filters)));
            if (hasText) s.sort(so -> so.score(sc -> sc.order(SortOrder.Desc)));
            s.sort(so -> so.field(f -> f.field("createdAt").order(SortOrder.Desc)));
            s.aggregations("topic", a -> a.terms(t -> t.field("topics.keyword").size(50)));
            s.aggregations("roundType", a -> a.terms(t -> t.field("roundType.keyword").size(30)));
            s.aggregations("company", a -> a.terms(t -> t.field("companyId").size(100)));
            s.aggregations("difficulty", a -> a.terms(t -> t.field("difficulty").size(5)));
            s.aggregations("outcome", a -> a.terms(t -> t.field("outcome").size(5)));
            return s;
        }, Void.class);

        List<Long> ids = r.hits().hits().stream().map(h -> Long.valueOf(h.id())).toList();
        long total = r.hits().total() == null ? ids.size() : r.hits().total().value();
        Map<String, Map<String, Long>> facets = new LinkedHashMap<>();
        for (String name : ExperienceSearchService.FACETS) facets.put(name, buckets(r.aggregations().get(name)));
        return new SearchPage(ids, total, facets);
    }

    private static Map<String, Long> buckets(Aggregate agg) {
        Map<String, Long> out = new HashMap<>();
        if (agg == null) return out;
        if (agg.isSterms()) agg.sterms().buckets().array().forEach(b -> out.put(b.key().stringValue(), b.docCount()));
        if (agg.isLterms()) agg.lterms().buckets().array().forEach(b -> out.put(String.valueOf(b.key()), b.docCount()));
        return out;
    }

    private static Query term(String field, FieldValue value) {
        return Query.of(q -> q.term(t -> t.field(field).value(value)));
    }

    private ElasticsearchClient client() {
        return clientProvider.getObject();
    }

    private static void ensureIndex(ElasticsearchClient es) throws IOException {
        if (es.indices().exists(e -> e.index(INDEX)).value()) return;
        es.indices().create(c -> c.index(INDEX).mappings(m -> m
                .properties("companyId", p -> p.long_(l -> l))
                .properties("companyName", p -> p.text(t -> t.fields("keyword", f -> f.keyword(k -> k))))
                .properties("sector", p -> p.keyword(k -> k))
                .properties("roundNumber", p -> p.integer(i -> i))
                .properties("roundType", p -> p.text(t -> t.fields("keyword", f -> f.keyword(k -> k))))
                .properties("outcome", p -> p.keyword(k -> k))
                .properties("difficulty", p -> p.integer(i -> i))
                .properties("topics", p -> p.text(t -> t.fields("keyword", f -> f.keyword(k -> k))))
                .properties("questions", p -> p.text(t -> t.analyzer("english")))
                .properties("tips", p -> p.text(t -> t.analyzer("english")))
                .properties("createdAt", p -> p.date(d -> d))));
        log.info("Created Elasticsearch index '{}'", INDEX);
    }

    private static void bulk(ElasticsearchClient es, List<SearchDoc> upserts, List<Long> deletes) throws IOException {
        if (upserts.isEmpty() && deletes.isEmpty()) return;
        BulkRequest.Builder br = new BulkRequest.Builder().index(INDEX).refresh(Refresh.WaitFor);
        upserts.forEach(d -> br.operations(op -> op.index(i -> i.id(d.id().toString()).document(d))));
        deletes.forEach(id -> br.operations(op -> op.delete(dl -> dl.id(id.toString()))));
        var res = es.bulk(br.build());
        if (res.errors()) {
            res.items().stream().filter(i -> i.error() != null).findFirst()
                    .ifPresent(i -> log.warn("Elasticsearch bulk item failed: {}", i.error().reason()));
        }
    }
}
