package com.scheduling.masterclass.service;

import com.scheduling.masterclass.domain.ScheduledTaskConfig;
import com.scheduling.masterclass.domain.ScheduledTaskConfig.TriggerType;
import com.scheduling.masterclass.repository.ScheduledTaskConfigRepository;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for DynamicSchedulerService.
 *
 * Tests verify runtime scheduling, cancellation, and status queries.
 */
@SpringBootTest
@DisplayName("DynamicSchedulerService Tests")
class DynamicSchedulerServiceTest {

    @Autowired
    private DynamicSchedulerService dynamicSchedulerService;

    @Autowired
    private ScheduledTaskConfigRepository configRepository;

    @AfterEach
    void tearDown() {
        // Cancel all dynamically scheduled tasks and clean the DB
        dynamicSchedulerService.cancelAll();
        configRepository.deleteAll();
    }

    private ScheduledTaskConfig fixedRateConfig(String name, long intervalMs) {
        ScheduledTaskConfig config = new ScheduledTaskConfig();
        config.setTaskName(name);
        config.setTaskClass("com.scheduling.masterclass.service.DynamicSchedulerServiceTest$NoOpTask");
        config.setTriggerType(TriggerType.FIXED_RATE);
        config.setIntervalMs(intervalMs);
        config.setEnabled(true);
        return config;
    }

    private ScheduledTaskConfig cronConfig(String name, String expression) {
        ScheduledTaskConfig config = new ScheduledTaskConfig();
        config.setTaskName(name);
        config.setTaskClass("NoOpTask");
        config.setTriggerType(TriggerType.CRON);
        config.setCronExpression(expression);
        config.setEnabled(true);
        return config;
    }

    // ─── Tests ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("schedule() should register the task as active")
    void scheduleShouldRegisterTask() {
        ScheduledTaskConfig config = configRepository.save(fixedRateConfig("test-task-1", 5000));
        dynamicSchedulerService.schedule(config);

        assertThat(dynamicSchedulerService.isScheduled("test-task-1")).isTrue();
    }

    @Test
    @DisplayName("cancel() should remove the task from active registry")
    void cancelShouldDeregisterTask() {
        ScheduledTaskConfig config = configRepository.save(fixedRateConfig("test-task-2", 5000));
        dynamicSchedulerService.schedule(config);

        boolean cancelled = dynamicSchedulerService.cancel("test-task-2");

        assertThat(cancelled).isTrue();
        assertThat(dynamicSchedulerService.isScheduled("test-task-2")).isFalse();
    }

    @Test
    @DisplayName("cancel() on non-existent task should return false")
    void cancelNonExistentTaskShouldReturnFalse() {
        boolean cancelled = dynamicSchedulerService.cancel("non-existent");
        assertThat(cancelled).isFalse();
    }

    @Test
    @DisplayName("isScheduled() should return false for unknown task")
    void isScheduledReturnsFalseForUnknown() {
        assertThat(dynamicSchedulerService.isScheduled("unknown-task")).isFalse();
    }

    @Test
    @DisplayName("getScheduledTaskNames() should list all active tasks")
    void getScheduledTaskNamesShouldListActiveTasks() {
        ScheduledTaskConfig c1 = configRepository.save(fixedRateConfig("task-a", 5000));
        ScheduledTaskConfig c2 = configRepository.save(fixedRateConfig("task-b", 5000));

        dynamicSchedulerService.schedule(c1);
        dynamicSchedulerService.schedule(c2);

        List<String> names = dynamicSchedulerService.getScheduledTaskNames();
        assertThat(names).contains("task-a", "task-b");
    }

    @Test
    @DisplayName("Scheduling a cron task should register as active")
    void scheduleCronTaskShouldRegister() {
        ScheduledTaskConfig config = configRepository.save(cronConfig("cron-task-1", "*/1 * * * * *"));
        dynamicSchedulerService.schedule(config);

        assertThat(dynamicSchedulerService.isScheduled("cron-task-1")).isTrue();
    }

    @Test
    @DisplayName("Fixed-delay task should be registered separately from fixed-rate")
    void scheduleFixedDelayTask() {
        ScheduledTaskConfig config = configRepository.save(fixedRateConfig("delay-task-1", 5000));
        config.setTriggerType(TriggerType.FIXED_DELAY);

        dynamicSchedulerService.schedule(config);

        assertThat(dynamicSchedulerService.isScheduled("delay-task-1")).isTrue();
    }

    @Test
    @DisplayName("cancelAll() should deregister all active tasks")
    void cancelAllShouldClearRegistry() {
        ScheduledTaskConfig c1 = configRepository.save(fixedRateConfig("bulk-task-a", 5000));
        ScheduledTaskConfig c2 = configRepository.save(fixedRateConfig("bulk-task-b", 5000));
        dynamicSchedulerService.schedule(c1);
        dynamicSchedulerService.schedule(c2);

        dynamicSchedulerService.cancelAll();

        assertThat(dynamicSchedulerService.getScheduledTaskNames()).isEmpty();
    }

    @Test
    @DisplayName("Dynamic task executes within expected time window")
    void dynamicTaskShouldExecute() {
        // Use a very short interval so the task fires quickly
        ScheduledTaskConfig config = configRepository.save(fixedRateConfig("exec-task", 300));
        dynamicSchedulerService.schedule(config);

        // lastRunAt should be populated after the task executes
        Awaitility.await()
                .atMost(Duration.ofSeconds(3))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    ScheduledTaskConfig updated = configRepository.findByTaskName("exec-task").orElseThrow();
                    assertThat(updated.getLastRunAt()).isNotNull();
                });
    }
}
