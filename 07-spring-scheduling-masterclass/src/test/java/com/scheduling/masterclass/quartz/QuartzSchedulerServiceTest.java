package com.scheduling.masterclass.quartz;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.quartz.JobDataMap;
import org.quartz.SchedulerException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for QuartzSchedulerService.
 *
 * Tests verify runtime scheduling operations against an in-memory Quartz
 * scheduler (RAMJobStore).
 */
@SpringBootTest
@DisplayName("QuartzSchedulerService Tests")
class QuartzSchedulerServiceTest {

    @Autowired
    private QuartzSchedulerService quartzSchedulerService;

    @AfterEach
    void cleanUp() {
        // Remove any dynamically created jobs so tests are isolated
        try {
            List<String> jobs = quartzSchedulerService.getAllJobNames();
            for (String jobKey : jobs) {
                String[] parts = jobKey.split("\\.");
                if (parts.length == 2) {
                    quartzSchedulerService.deleteJob(parts[1], parts[0]);
                }
            }
        } catch (Exception ignored) {
        }
    }

    // ─── scheduleNow ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("scheduleNow should register job in Quartz")
    void scheduleNowShouldRegisterJob() throws SchedulerException {
        JobDataMap data = new JobDataMap();
        data.put("reportType", "IMMEDIATE");
        quartzSchedulerService.scheduleNow(
                ReportGenerationJob.class, "immediateReport", "testGroup", data);

        assertThat(quartzSchedulerService.isJobScheduled("immediateReport", "testGroup")).isTrue();
    }

    @Test
    @DisplayName("scheduleNow can schedule different jobs independently")
    void scheduleNowMultipleJobs() throws SchedulerException {
        JobDataMap d1 = new JobDataMap(); d1.put("reportType", "T1");
        JobDataMap d2 = new JobDataMap(); d2.put("reportType", "T2");
        quartzSchedulerService.scheduleNow(ReportGenerationJob.class, "report1", "grp", d1);
        quartzSchedulerService.scheduleNow(ReportGenerationJob.class, "report2", "grp", d2);

        assertThat(quartzSchedulerService.isJobScheduled("report1", "grp")).isTrue();
        assertThat(quartzSchedulerService.isJobScheduled("report2", "grp")).isTrue();
    }

    // ─── scheduleCron ────────────────────────────────────────────────────────

    @Test
    @DisplayName("scheduleCron should register job with cron trigger")
    void scheduleCronShouldRegisterJob() throws SchedulerException {
        quartzSchedulerService.scheduleCron(
                DataCleanupJob.class, "cleanupCron", "cronGroup",
                "0/30 * * * * ?", new JobDataMap());

        assertThat(quartzSchedulerService.isJobScheduled("cleanupCron", "cronGroup")).isTrue();
    }

    // ─── scheduleInterval ────────────────────────────────────────────────────

    @Test
    @DisplayName("scheduleInterval should register job with simple trigger")
    void scheduleIntervalShouldRegisterJob() throws SchedulerException {
        JobDataMap d = new JobDataMap(); d.put("reportType", "INTERVAL");
        quartzSchedulerService.scheduleInterval(
                ReportGenerationJob.class, "intervalReport", "intervalGroup",
                60_000L, 3, d);

        assertThat(quartzSchedulerService.isJobScheduled("intervalReport", "intervalGroup")).isTrue();
    }

    // ─── pauseJob / resumeJob ────────────────────────────────────────────────

    @Test
    @DisplayName("pauseJob and resumeJob should complete without exception")
    void pauseAndResumeShouldWork() throws SchedulerException {
        quartzSchedulerService.scheduleCron(
                DataCleanupJob.class, "pauseTestJob", "pauseGroup",
                "0 0 * * * ?", new JobDataMap());

        // Should not throw
        quartzSchedulerService.pauseJob("pauseTestJob", "pauseGroup");
        quartzSchedulerService.resumeJob("pauseTestJob", "pauseGroup");

        assertThat(quartzSchedulerService.isJobScheduled("pauseTestJob", "pauseGroup")).isTrue();
    }

    // ─── deleteJob ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteJob should remove job from Quartz")
    void deleteJobShouldRemoveJob() throws SchedulerException {
        JobDataMap del = new JobDataMap(); del.put("reportType", "DELETE_TEST");
        quartzSchedulerService.scheduleNow(
                ReportGenerationJob.class, "toDelete", "deleteGroup", del);

        assertThat(quartzSchedulerService.isJobScheduled("toDelete", "deleteGroup")).isTrue();

        quartzSchedulerService.deleteJob("toDelete", "deleteGroup");

        // After deletion, job should no longer be scheduled
        assertThat(quartzSchedulerService.isJobScheduled("toDelete", "deleteGroup")).isFalse();
    }

    // ─── getAllJobNames ───────────────────────────────────────────────────────

    @Test
    @DisplayName("getAllJobNames should include newly scheduled jobs")
    void getAllJobNamesShouldIncludeNewJobs() throws SchedulerException {
        JobDataMap list = new JobDataMap(); list.put("reportType", "LIST_TEST");
        quartzSchedulerService.scheduleNow(
                ReportGenerationJob.class, "listJob1", "listGroup", list);

        List<String> names = quartzSchedulerService.getAllJobNames();
        assertThat(names).isNotNull();
        assertThat(names.stream().anyMatch(n -> n.contains("listJob1"))).isTrue();
    }

    @Test
    @DisplayName("isJobScheduled returns false for non-existent job")
    void isJobScheduledReturnsFalseForUnknown() throws SchedulerException {
        assertThat(quartzSchedulerService.isJobScheduled("ghost-job", "ghost-group")).isFalse();
    }
}
