package com.scheduling.masterclass.service;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.domain.ScheduledTaskConfig;
import com.scheduling.masterclass.repository.JobExecutionLogRepository;
import com.scheduling.masterclass.repository.ScheduledTaskConfigRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.scheduling.support.PeriodicTrigger;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

/**
 * Dynamic task scheduler — add, remove, or reschedule tasks at runtime via REST.
 *
 * Demonstrates:
 *  - TaskScheduler.schedule(Runnable, Trigger)
 *  - CronTrigger and PeriodicTrigger
 *  - ScheduledFuture management (cancel, reschedule)
 *  - ConcurrentHashMap for thread-safe future registry
 */
@Service
public class DynamicSchedulerService {

    private static final Logger log = LoggerFactory.getLogger(DynamicSchedulerService.class);

    private final TaskScheduler                        taskScheduler;
    private final ScheduledTaskConfigRepository        configRepo;
    private final JobExecutionLogRepository            logRepo;
    private final Map<String, ScheduledFuture<?>>      futures = new ConcurrentHashMap<>();

    public DynamicSchedulerService(TaskScheduler taskScheduler,
                                   ScheduledTaskConfigRepository configRepo,
                                   JobExecutionLogRepository logRepo) {
        this.taskScheduler = taskScheduler;
        this.configRepo    = configRepo;
        this.logRepo       = logRepo;
    }

    /**
     * Schedule (or reschedule) a named task.
     * If a task with the same name is already running, it is cancelled first.
     */
    public void schedule(ScheduledTaskConfig config) {
        cancelIfRunning(config.getTaskName());

        Runnable task = buildRunnable(config);

        ScheduledFuture<?> future = switch (config.getTriggerType()) {
            case FIXED_RATE -> {
                PeriodicTrigger trigger = new PeriodicTrigger(
                        Duration.ofMillis(config.getIntervalMs()));
                trigger.setFixedRate(true);
                yield taskScheduler.schedule(task, trigger);
            }
            case FIXED_DELAY -> {
                PeriodicTrigger trigger = new PeriodicTrigger(
                        Duration.ofMillis(config.getIntervalMs()));
                trigger.setFixedRate(false);
                yield taskScheduler.schedule(task, trigger);
            }
            case CRON -> taskScheduler.schedule(task,
                    new CronTrigger(config.getCronExpression()));
        };

        futures.put(config.getTaskName(), future);
        log.info("Scheduled task '{}' with trigger {}", config.getTaskName(), config.getTriggerType());
    }

    /** Cancel a running task by name. Returns true if cancelled. */
    public boolean cancel(String taskName) {
        return cancelIfRunning(taskName);
    }

    /** Returns true if a task with this name is currently scheduled. */
    public boolean isScheduled(String taskName) {
        ScheduledFuture<?> f = futures.get(taskName);
        return f != null && !f.isCancelled() && !f.isDone();
    }

    /** Returns names of all currently scheduled tasks. */
    public List<String> getScheduledTaskNames() {
        return futures.entrySet().stream()
                .filter(e -> !e.getValue().isCancelled() && !e.getValue().isDone())
                .map(Map.Entry::getKey)
                .toList();
    }

    /** Cancel all tasks on shutdown. */
    @PreDestroy
    public void cancelAll() {
        futures.values().forEach(f -> f.cancel(false));
        futures.clear();
        log.info("All dynamic scheduled tasks cancelled");
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private boolean cancelIfRunning(String taskName) {
        ScheduledFuture<?> existing = futures.remove(taskName);
        if (existing != null && !existing.isCancelled()) {
            existing.cancel(false);
            log.info("Cancelled existing task '{}'", taskName);
            return true;
        }
        return false;
    }

    private Runnable buildRunnable(ScheduledTaskConfig config) {
        return () -> {
            JobExecutionLog audit = JobExecutionLog.start(config.getTaskName(),
                    Thread.currentThread().getName());
            logRepo.save(audit);
            try {
                log.info("[dynamic] running task '{}'", config.getTaskName());
                // Update last run timestamp
                configRepo.findByTaskName(config.getTaskName()).ifPresent(c -> {
                    c.setLastRunAt(Instant.now());
                    configRepo.save(c);
                });
                audit.complete();
            } catch (Exception e) {
                audit.fail(e.getMessage());
                log.error("[dynamic] task '{}' failed", config.getTaskName(), e);
            } finally {
                logRepo.save(audit);
            }
        };
    }
}
