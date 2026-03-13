package com.emailmaster.dto;

import java.util.Map;

/**
 * Email delivery statistics returned from GET /api/emails/stats.
 */
public record EmailStatsDto(
    long totalEmails,
    long sentCount,
    long failedCount,
    long pendingCount,
    long permanentlyFailedCount,
    long sentLast24h,
    Map<String, Long> countByStatus
) {}
