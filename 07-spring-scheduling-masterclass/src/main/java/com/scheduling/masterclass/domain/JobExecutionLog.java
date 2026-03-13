package com.scheduling.masterclass.domain;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Audit log for every scheduled job execution.
 *
 * Tracks: job name, status (SUCCESS / FAILED / RUNNING),
 * start/end time, duration, and any error message.
 */
@Entity
@Table(name = "job_execution_log",
       indexes = {
           @Index(name = "idx_job_name", columnList = "jobName"),
           @Index(name = "idx_status",   columnList = "status"),
           @Index(name = "idx_started_at", columnList = "startedAt")
       })
public class JobExecutionLog {

    public enum Status { RUNNING, SUCCESS, FAILED, SKIPPED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String jobName;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(nullable = false)
    private Instant startedAt;

    private Instant completedAt;

    /** Duration in milliseconds; null if still running. */
    private Long durationMs;

    @Column(length = 2000)
    private String errorMessage;

    /** Which node executed this job (useful in clustered deployments). */
    private String executedBy;

    public JobExecutionLog() {}

    public static JobExecutionLog start(String jobName, String executedBy) {
        JobExecutionLog log = new JobExecutionLog();
        log.jobName    = jobName;
        log.status     = Status.RUNNING;
        log.startedAt  = Instant.now();
        log.executedBy = executedBy;
        return log;
    }

    public void complete() {
        this.completedAt = Instant.now();
        this.durationMs  = completedAt.toEpochMilli() - startedAt.toEpochMilli();
        this.status      = Status.SUCCESS;
    }

    public void fail(String errorMessage) {
        this.completedAt  = Instant.now();
        this.durationMs   = completedAt.toEpochMilli() - startedAt.toEpochMilli();
        this.status       = Status.FAILED;
        this.errorMessage = errorMessage;
    }

    // Getters & setters
    public Long getId()                    { return id; }
    public String getJobName()             { return jobName; }
    public void setJobName(String v)       { this.jobName = v; }
    public Status getStatus()              { return status; }
    public void setStatus(Status v)        { this.status = v; }
    public Instant getStartedAt()          { return startedAt; }
    public void setStartedAt(Instant v)    { this.startedAt = v; }
    public Instant getCompletedAt()        { return completedAt; }
    public void setCompletedAt(Instant v)  { this.completedAt = v; }
    public Long getDurationMs()            { return durationMs; }
    public void setDurationMs(Long v)      { this.durationMs = v; }
    public String getErrorMessage()        { return errorMessage; }
    public void setErrorMessage(String v)  { this.errorMessage = v; }
    public String getExecutedBy()          { return executedBy; }
    public void setExecutedBy(String v)    { this.executedBy = v; }
}
