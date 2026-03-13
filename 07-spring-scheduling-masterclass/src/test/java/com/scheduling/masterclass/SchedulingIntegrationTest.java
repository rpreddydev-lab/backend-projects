package com.scheduling.masterclass;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.domain.ScheduledTaskConfig;
import com.scheduling.masterclass.domain.ScheduledTaskConfig.TriggerType;
import com.scheduling.masterclass.quartz.QuartzSchedulerService;
import com.scheduling.masterclass.quartz.ReportGenerationJob;
import com.scheduling.masterclass.repository.JobExecutionLogRepository;
import com.scheduling.masterclass.repository.ScheduledTaskConfigRepository;
import com.scheduling.masterclass.service.*;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.quartz.JobDataMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end integration tests.
 *
 * Loads the full application context with H2 + in-memory Quartz.
 * Tests verify that all scheduling layers work together correctly.
 */
@SpringBootTest
@DisplayName("Scheduling Integration Tests")
class SchedulingIntegrationTest {

    @Autowired private FixedSchedulerService fixedSchedulerService;
    @Autowired private DynamicSchedulerService dynamicSchedulerService;
    @Autowired private AsyncTaskService asyncTaskService;
    @Autowired private JobAuditService jobAuditService;
    @Autowired private ScheduledTaskManagementService managementService;
    @Autowired private QuartzSchedulerService quartzSchedulerService;
    @Autowired private JobExecutionLogRepository logRepository;
    @Autowired private ScheduledTaskConfigRepository configRepository;

    @AfterEach
    void cleanUp() {
        dynamicSchedulerService.cancelAll();
        logRepository.deleteAll();
        configRepository.deleteAll();
        fixedSchedulerService.resetCounters();
        asyncTaskService.resetCounters();
    }

    // ─── @Scheduled Integration ───────────────────────────────────────────────

    @Test
    @DisplayName("Fixed-rate @Scheduled method should write audit logs to database")
    void fixedRateTaskShouldPersistAuditLogs() {
        Awaitility.await()
                .atMost(Duration.ofSeconds(4))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() -> {
                    List<JobExecutionLog> logs = jobAuditService.findByJobName("fixed-rate-task");
                    assertThat(logs).isNotEmpty();
                    assertThat(logs.get(0).getStatus()).isEqualTo(JobExecutionLog.Status.SUCCESS);
                });
    }

    @Test
    @DisplayName("Cron @Scheduled method should write audit logs to database")
    void cronTaskShouldPersistAuditLogs() {
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() -> {
                    List<JobExecutionLog> logs = jobAuditService.findByJobName("cron-task");
                    assertThat(logs).isNotEmpty();
                });
    }

    // ─── Dynamic Scheduling Integration ──────────────────────────────────────

    @Test
    @DisplayName("ScheduledTaskManagementService should create and schedule a dynamic task")
    void dynamicTaskShouldBeCreatedAndScheduled() {
        ScheduledTaskConfig config = new ScheduledTaskConfig();
        config.setTaskName("integration-dynamic-task");
        config.setTaskClass("com.example.NoOpTask");
        config.setTriggerType(TriggerType.FIXED_RATE);
        config.setIntervalMs(500L);
        config.setEnabled(true);

        ScheduledTaskConfig created = managementService.createTask(config);

        assertThat(created.getId()).isNotNull();
        assertThat(managementService.isActive("integration-dynamic-task")).isTrue();
    }

    @Test
    @DisplayName("Disabling a task should cancel its dynamic schedule")
    void disablingTaskShouldCancelSchedule() {
        ScheduledTaskConfig config = new ScheduledTaskConfig();
        config.setTaskName("disable-test-task");
        config.setTaskClass("com.example.NoOpTask");
        config.setTriggerType(TriggerType.FIXED_RATE);
        config.setIntervalMs(500L);
        config.setEnabled(true);
        ScheduledTaskConfig created = managementService.createTask(config);

        managementService.disableTask(created.getId());

        assertThat(managementService.isActive("disable-test-task")).isFalse();
    }

    @Test
    @DisplayName("Deleting a task should cancel its schedule and remove from DB")
    void deletingTaskShouldCancelAndRemove() {
        ScheduledTaskConfig config = new ScheduledTaskConfig();
        config.setTaskName("delete-test-task");
        config.setTaskClass("com.example.NoOpTask");
        config.setTriggerType(TriggerType.FIXED_RATE);
        config.setIntervalMs(500L);
        config.setEnabled(true);
        ScheduledTaskConfig created = managementService.createTask(config);

        managementService.deleteTask(created.getId());

        assertThat(managementService.isActive("delete-test-task")).isFalse();
        assertThat(managementService.findAll())
                .noneMatch(t -> t.getTaskName().equals("delete-test-task"));
    }

    // ─── Async Integration ────────────────────────────────────────────────────

    @Test
    @DisplayName("Async processAsync should complete and return a result")
    void asyncProcessShouldComplete() throws Exception {
        CompletableFuture<String> future = asyncTaskService.processAsync("integration-test");
        String result = future.get();
        assertThat(result).isNotBlank();
    }

    @Test
    @DisplayName("computeSum should produce correct result asynchronously")
    void asyncComputeSumShouldBeCorrect() throws Exception {
        CompletableFuture<Integer> result = asyncTaskService.computeSum(1, 10);
        assertThat(result.get()).isEqualTo(55);
    }

    // ─── Quartz Integration ───────────────────────────────────────────────────

    @Test
    @DisplayName("Quartz scheduleNow should register job in scheduler")
    void quartzScheduleNowShouldRegisterJob() throws Exception {
        JobDataMap data = new JobDataMap();
        data.put("reportType", "INTEGRATION");
        quartzSchedulerService.scheduleNow(
                ReportGenerationJob.class, "integrationReport", "integrationGroup", data);

        assertThat(quartzSchedulerService.isJobScheduled("integrationReport", "integrationGroup"))
                .isTrue();

        // cleanup
        quartzSchedulerService.deleteJob("integrationReport", "integrationGroup");
    }

    // ─── JobAudit Integration ─────────────────────────────────────────────────

    @Test
    @DisplayName("JobAuditService.getJobStats should return map with statsData key")
    void jobStatsShouldReturnMap() {
        // Insert a log manually so stats have data
        JobExecutionLog log = logRepository.save(
                JobExecutionLog.start("stats-test-job", "integration"));
        log.complete();
        logRepository.save(log);

        Map<String, Object> stats = jobAuditService.getJobStats();
        assertThat(stats).isNotNull().isNotEmpty();
    }

    // ─── Context Load ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("Spring application context should load without errors")
    void contextShouldLoad() {
        assertThat(fixedSchedulerService).isNotNull();
        assertThat(dynamicSchedulerService).isNotNull();
        assertThat(asyncTaskService).isNotNull();
        assertThat(quartzSchedulerService).isNotNull();
        assertThat(managementService).isNotNull();
    }
}
