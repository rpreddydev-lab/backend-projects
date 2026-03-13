package com.reportmaster.dto;

import java.util.Map;

public record ReportStatsDto(
        long totalJobs,
        long completedToday,
        long pendingJobs,
        long runningJobs,
        long failedJobs,
        Map<String, Long> byStatus,
        Map<String, Long> byFormat,
        Map<String, Long> byType,
        double avgDurationMs
) {}
