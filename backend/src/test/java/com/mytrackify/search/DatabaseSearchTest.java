package com.mytrackify.search;

import com.mytrackify.dto.response.StudentViews.SearchQuery;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DatabaseSearchTest {

    private static final List<SearchDoc> DOCS = List.of(
            doc(1L, 10L, "Google", "Technical Interview", 4, List.of("Graphs", "Trees"),
                    "Asked a graph problem: shortest path with Dijkstra", "2026-01-01T10:00"),
            doc(2L, 10L, "Google", "Online Assessment", 3, List.of("Arrays"),
                    "Two array questions and one on graph coloring", "2026-02-01T10:00"),
            doc(3L, 20L, "Amazon", "Technical Interview", 4, List.of("Graphs"),
                    "BFS on a grid, then graph cycle detection; graph follow-ups", "2026-03-01T10:00"));

    @Test
    void everyWordMustMatchAndMoreMatchesRankHigher() {
        SearchPage p = ExperienceSearchService.searchDocs(DOCS, query("graph", List.of(), null, null));
        assertEquals(List.of(3L, 1L, 2L), p.ids()); // doc 3 says "graph" three times (incl. topic)
        assertEquals(List.of(1L), ExperienceSearchService.searchDocs(DOCS, query("graph dijkstra", List.of(), null, null)).ids());
    }

    @Test
    void filtersCombineAndFacetsCountTheFilteredSet() {
        SearchPage p = ExperienceSearchService.searchDocs(DOCS, query(null, List.of("Graphs"), "Technical Interview", null));
        assertEquals(List.of(3L, 1L), p.ids()); // no text: newest first
        assertEquals(2, p.total());
        assertEquals(1L, p.facets().get("topic").get("Trees"));
        assertEquals(2L, p.facets().get("topic").get("Graphs"));
        assertEquals(1L, p.facets().get("company").get("20"));
        assertEquals(List.of(1L), ExperienceSearchService.searchDocs(DOCS, query(null, List.of("Graphs", "Trees"), null, null)).ids());
        assertEquals(List.of(2L, 1L), ExperienceSearchService.searchDocs(DOCS, query(null, List.of(), null, 10L)).ids());
    }

    @Test
    void pagesAreSlicedAfterRanking() {
        SearchPage p = ExperienceSearchService.searchDocs(DOCS, new SearchQuery(null, List.of(), null, null, null, null, 1, 2));
        assertEquals(List.of(1L), p.ids());
        assertEquals(3, p.total());
    }

    private static SearchQuery query(String q, List<String> topics, String roundType, Long companyId) {
        return new SearchQuery(q, topics, roundType, companyId, null, null, 0, 20);
    }

    private static SearchDoc doc(Long id, Long companyId, String company, String roundType, int difficulty,
                                 List<String> topics, String questions, String createdAt) {
        return new SearchDoc(id, companyId, company, "Product", 1, roundType, "Passed", difficulty, topics,
                questions, null, createdAt);
    }
}
