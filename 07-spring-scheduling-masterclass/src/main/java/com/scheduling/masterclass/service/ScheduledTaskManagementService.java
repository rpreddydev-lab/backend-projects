package com.scheduling.masterclass.service;

import com.scheduling.masterclass.domain.ScheduledTaskConfig;
import com.scheduling.masterclass.repository.ScheduledTaskConfigRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Manages CRUD for ScheduledTaskConfig and integrates with DynamicSchedulerService.
 *
 * Demonstrates:
 *  - @PostConstruct to reload + re-schedule all enabled tasks on application startup
 *  - CRUD with automatic reschedule on update
 *  - Enable / disable toggles that start or stop dynamic scheduling
 */
@Service
public class ScheduledTaskManagementService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledTaskManagementService.class);

    private final ScheduledTaskConfigRepository taskConfigRepository;
    private final DynamicSchedulerService dynamicSchedulerService;

    public ScheduledTaskManagementService(ScheduledTaskConfigRepository taskConfigRepository,
                                          DynamicSchedulerService dynamicSchedulerService) {
        this.taskConfigRepository = taskConfigRepository;
        this.dynamicSchedulerService = dynamicSchedulerService;
    }

    // ─── Startup ────────────────────────────────────────────────────────────

    /**
     * After the application context is fully initialised, load all enabled
     * task configs from the database and schedule them dynamically.
     *
     * This ensures that any tasks persisted in a previous run are
     * automatically re-scheduled after a restart.
     */
    @PostConstruct
    public void loadAndScheduleAllEnabled() {
        List<ScheduledTaskConfig> enabledTasks = taskConfigRepository.findByEnabled(true);
        log.info("Loading {} enabled dynamic task(s) from database on startup", enabledTasks.size());
        enabledTasks.forEach(config -> {
            try {
                dynamicSchedulerService.schedule(config);
                log.info("Auto-scheduled task '{}' ({})", config.getTaskName(), config.getTriggerType());
            } catch (Exception e) {
                log.error("Failed to auto-schedule task '{}': {}", config.getTaskName(), e.getMessage());
            }
        });
    }

    // ─── Create ──────────────────────────────────────────────────────────────

    @Transactional
    public ScheduledTaskConfig createTask(ScheduledTaskConfig config) {
        if (taskConfigRepository.existsByTaskName(config.getTaskName())) {
            throw new IllegalArgumentException("Task already exists: " + config.getTaskName());
        }
        ScheduledTaskConfig saved = taskConfigRepository.save(config);
        if (Boolean.TRUE.equals(saved.getEnabled())) {
            dynamicSchedulerService.schedule(saved);
            log.info("Created and scheduled task '{}'", saved.getTaskName());
        }
        return saved;
    }

    // ─── Read ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ScheduledTaskConfig> findAll() {
        return taskConfigRepository.findAll();
    }

    @Transactional(readOnly = true)
    public ScheduledTaskConfig findById(Long id) {
        return taskConfigRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Task not found: " + id));
    }

    @Transactional(readOnly = true)
    public ScheduledTaskConfig findByName(String taskName) {
        return taskConfigRepository.findByTaskName(taskName)
                .orElseThrow(() -> new IllegalArgumentException("Task not found: " + taskName));
    }

    // ─── Update ──────────────────────────────────────────────────────────────

    @Transactional
    public ScheduledTaskConfig updateTask(Long id, ScheduledTaskConfig updated) {
        ScheduledTaskConfig existing = findById(id);

        // Cancel old schedule if running
        dynamicSchedulerService.cancel(existing.getTaskName());

        // Apply updates
        existing.setTaskClass(updated.getTaskClass());
        existing.setTriggerType(updated.getTriggerType());
        existing.setIntervalMs(updated.getIntervalMs());
        existing.setCronExpression(updated.getCronExpression());
        existing.setEnabled(updated.getEnabled());

        ScheduledTaskConfig saved = taskConfigRepository.save(existing);

        // Re-schedule if still enabled
        if (Boolean.TRUE.equals(saved.getEnabled())) {
            dynamicSchedulerService.schedule(saved);
            log.info("Updated and rescheduled task '{}'", saved.getTaskName());
        }
        return saved;
    }

    // ─── Delete ──────────────────────────────────────────────────────────────

    @Transactional
    public void deleteTask(Long id) {
        ScheduledTaskConfig config = findById(id);
        dynamicSchedulerService.cancel(config.getTaskName());
        taskConfigRepository.delete(config);
        log.info("Deleted task '{}'", config.getTaskName());
    }

    // ─── Enable / Disable ───────────────────────────────────────────────────

    @Transactional
    public ScheduledTaskConfig enableTask(Long id) {
        ScheduledTaskConfig config = findById(id);
        config.setEnabled(true);
        ScheduledTaskConfig saved = taskConfigRepository.save(config);
        dynamicSchedulerService.schedule(saved);
        log.info("Enabled task '{}'", saved.getTaskName());
        return saved;
    }

    @Transactional
    public ScheduledTaskConfig disableTask(Long id) {
        ScheduledTaskConfig config = findById(id);
        dynamicSchedulerService.cancel(config.getTaskName());
        config.setEnabled(false);
        ScheduledTaskConfig saved = taskConfigRepository.save(config);
        log.info("Disabled task '{}'", saved.getTaskName());
        return saved;
    }

    // ─── Info ────────────────────────────────────────────────────────────────

    public List<String> getActiveTaskNames() {
        return dynamicSchedulerService.getScheduledTaskNames();
    }

    public boolean isActive(String taskName) {
        return dynamicSchedulerService.isScheduled(taskName);
    }
}
