package com.reportmaster.dto;

import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

public record ReportRequest(
        @NotNull(message = "Report type is required")
        ReportType reportType,

        @NotNull(message = "Report format is required")
        ReportFormat format,

        @Size(max = 255, message = "Title cannot exceed 255 characters")
        String title,

        @Size(max = 100, message = "requestedBy cannot exceed 100 characters")
        String requestedBy,

        /** Explicit column selection (null = all columns) */
        List<String> columns,

        /** Key-value filters applied to the dataset */
        Map<String, Object> filters,

        /** JPQL or native SQL for CUSTOM type */
        String customQuery,

        /** If true, run async and return a job ID instead of file bytes */
        boolean async,

        /** Hard row limit override (null = use app.report.max-rows) */
        Integer maxRows
) {
    public ReportRequest {
        if (title == null || title.isBlank()) {
            title = (reportType != null ? reportType.name() : "REPORT") + "_" + System.currentTimeMillis();
        }
        if (requestedBy == null || requestedBy.isBlank()) {
            requestedBy = "system";
        }
    }
}
