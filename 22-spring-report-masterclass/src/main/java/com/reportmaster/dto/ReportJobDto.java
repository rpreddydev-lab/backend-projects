package com.reportmaster.dto;

import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.domain.ReportType;

import java.time.Instant;

public record ReportJobDto(
        String id,
        ReportType reportType,
        ReportFormat format,
        ReportStatus status,
        String title,
        String requestedBy,
        Long rowCount,
        Long fileSizeBytes,
        String storagePath,
        String errorMessage,
        Long durationMs,
        Instant startedAt,
        Instant completedAt,
        Instant expiresAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static ReportJobDto from(ReportJob job) {
        return new ReportJobDto(
                job.getId(),
                job.getReportType(),
                job.getFormat(),
                job.getStatus(),
                job.getTitle(),
                job.getRequestedBy(),
                job.getRowCount(),
                job.getFileSizeBytes(),
                job.getStoragePath(),
                job.getErrorMessage(),
                job.getDurationMs(),
                job.getStartedAt(),
                job.getCompletedAt(),
                job.getExpiresAt(),
                job.getCreatedAt(),
                job.getUpdatedAt()
        );
    }

    public boolean isDownloadable() {
        return status == ReportStatus.COMPLETED && storagePath != null;
    }
}
