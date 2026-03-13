package com.sqladvanced.dto;

import java.math.BigDecimal;

/**
 * DTO for category price stats (MIN, MAX, AVG, NTILE percentile).
 * Note: AVG() in JPQL returns Double — we use Double here and convert in service if needed.
 */
public record CategoryStatsDto(
        String category,
        Long productCount,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Double avgPrice,
        Long totalStock
) {}
