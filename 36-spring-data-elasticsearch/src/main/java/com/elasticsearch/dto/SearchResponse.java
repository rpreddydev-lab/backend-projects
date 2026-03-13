package com.elasticsearch.dto;

import java.util.List;
import java.util.Map;

/**
 * Generic search response wrapping hits, pagination info, aggregations, and highlights.
 */
public record SearchResponse<T>(
        List<T> content,
        long totalHits,
        int page,
        int size,
        Map<String, List<String>> aggregations
) {
    public static <T> SearchResponse<T> of(List<T> content, long totalHits,
                                            int page, int size,
                                            Map<String, List<String>> aggregations) {
        return new SearchResponse<>(content, totalHits, page, size, aggregations);
    }
}
