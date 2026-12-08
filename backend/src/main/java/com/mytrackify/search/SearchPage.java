package com.mytrackify.search;

import java.util.List;
import java.util.Map;

/** What an engine returns: one page of ids in rank order, the total, and raw facet counts by facet name. */
record SearchPage(List<Long> ids, long total, Map<String, Map<String, Long>> facets) {}
