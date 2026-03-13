package com.sqladvanced.dto;

import java.math.BigDecimal;

/**
 * DTO for running-total / cumulative revenue per product.
 */
public record RunningTotalDto(
        Long orderId,
        String productName,
        String category,
        BigDecimal orderAmount,
        BigDecimal runningTotal,
        Long rowNum
) {}
