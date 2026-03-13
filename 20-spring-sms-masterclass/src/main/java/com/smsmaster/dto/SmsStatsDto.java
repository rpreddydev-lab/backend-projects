package com.smsmaster.dto;

import java.util.Map;

/**
 * Aggregate statistics across all SMS records.
 */
public record SmsStatsDto(
    long totalMessages,
    long sentCount,
    long deliveredCount,
    long failedCount,
    long pendingCount,
    long permanentlyFailedCount,
    long sentLast24h,
    Map<String, Long> countByStatus,
    Map<String, Long> countByProvider
) {}
