package com.batchmaster.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Persists execution metadata for every job run — separate from Spring Batch's
 * own BATCH_JOB_EXECUTION table so the app can query it freely.
 */
@Entity
@Table(name = "batch_job_logs", indexes = {
        @Index(name = "idx_job_log_name",   columnList = "jobName"),
        @Index(name = "idx_job_log_status", columnList = "status"),
        @Index(name = "idx_job_log_start",  columnList = "startedAt")
})
public class BatchJobLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String jobName;

    @Column
    private Long jobExecutionId;

    @Column(length = 50)
    private String status;       // STARTING, STARTED, COMPLETED, FAILED, STOPPED

    @Column
    private Long readCount;

    @Column
    private Long writeCount;

    @Column
    private Long skipCount;

    @Column
    private Long filterCount;

    @Column
    private Long commitCount;

    @Column
    private Long rollbackCount;

    @Column(length = 2000)
    private String jobParameters;

    @Column(columnDefinition = "TEXT")
    private String exitDescription;

    @Column
    private Instant startedAt;

    @Column
    private Instant completedAt;

    @Column
    private Long durationMs;

    @Column
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() { createdAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getJobName() { return jobName; }
    public void setJobName(String jobName) { this.jobName = jobName; }
    public Long getJobExecutionId() { return jobExecutionId; }
    public void setJobExecutionId(Long jobExecutionId) { this.jobExecutionId = jobExecutionId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getReadCount() { return readCount; }
    public void setReadCount(Long readCount) { this.readCount = readCount; }
    public Long getWriteCount() { return writeCount; }
    public void setWriteCount(Long writeCount) { this.writeCount = writeCount; }
    public Long getSkipCount() { return skipCount; }
    public void setSkipCount(Long skipCount) { this.skipCount = skipCount; }
    public Long getFilterCount() { return filterCount; }
    public void setFilterCount(Long filterCount) { this.filterCount = filterCount; }
    public Long getCommitCount() { return commitCount; }
    public void setCommitCount(Long commitCount) { this.commitCount = commitCount; }
    public Long getRollbackCount() { return rollbackCount; }
    public void setRollbackCount(Long rollbackCount) { this.rollbackCount = rollbackCount; }
    public String getJobParameters() { return jobParameters; }
    public void setJobParameters(String jobParameters) { this.jobParameters = jobParameters; }
    public String getExitDescription() { return exitDescription; }
    public void setExitDescription(String exitDescription) { this.exitDescription = exitDescription; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
