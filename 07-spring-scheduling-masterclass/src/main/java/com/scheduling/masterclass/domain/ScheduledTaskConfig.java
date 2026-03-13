package com.scheduling.masterclass.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

/**
 * Stores dynamic task configurations managed via the REST API.
 *
 * A ScheduledTaskConfig describes a Runnable task that should be
 * scheduled (or re-scheduled) at runtime using TaskScheduler.
 */
@Entity
@Table(name = "scheduled_task_config")
public class ScheduledTaskConfig {

    public enum TriggerType { FIXED_RATE, FIXED_DELAY, CRON }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false, unique = true)
    private String taskName;

    @NotBlank
    @Column(nullable = false)
    private String taskClass;   // fully-qualified class name of the Runnable

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TriggerType triggerType;

    /** For FIXED_RATE / FIXED_DELAY: interval in milliseconds. */
    private Long intervalMs;

    /** For CRON triggers, e.g. "0 * * * * *". */
    private String cronExpression;

    private Boolean enabled = true;

    private Instant createdAt  = Instant.now();
    private Instant updatedAt  = Instant.now();
    private Instant lastRunAt;

    public ScheduledTaskConfig() {}

    // Getters & setters
    public Long getId()                      { return id; }
    public String getTaskName()              { return taskName; }
    public void setTaskName(String v)        { this.taskName = v; }
    public String getTaskClass()             { return taskClass; }
    public void setTaskClass(String v)       { this.taskClass = v; }
    public TriggerType getTriggerType()      { return triggerType; }
    public void setTriggerType(TriggerType v){ this.triggerType = v; }
    public Long getIntervalMs()              { return intervalMs; }
    public void setIntervalMs(Long v)        { this.intervalMs = v; }
    public String getCronExpression()        { return cronExpression; }
    public void setCronExpression(String v)  { this.cronExpression = v; }
    public void setId(Long id)               { this.id = id; }
    public Boolean getEnabled()              { return enabled; }
    public void setEnabled(Boolean v)        { this.enabled = v; }
    public Instant getCreatedAt()            { return createdAt; }
    public void setCreatedAt(Instant v)      { this.createdAt = v; }
    public Instant getUpdatedAt()            { return updatedAt; }
    public void setUpdatedAt(Instant v)      { this.updatedAt = v; }
    public Instant getLastRunAt()            { return lastRunAt; }
    public void setLastRunAt(Instant v)      { this.lastRunAt = v; }
}
