package com.paymentgateway.dto;

import java.math.BigDecimal;
import java.util.Map;

public record PaymentStatsDto(
    long totalPayments,
    long todayPayments,
    BigDecimal totalSuccessVolume,
    BigDecimal totalRefundedVolume,
    Map<String, Long> countByStatus,
    Map<String, Long> countByProvider,
    long pendingWebhooks
) {}
