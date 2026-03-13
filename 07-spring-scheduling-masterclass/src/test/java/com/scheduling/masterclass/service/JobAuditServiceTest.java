package com.scheduling.masterclass.service;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.domain.JobExecutionLog.Status;
import com.scheduling.masterclass.repository.JobExecutionLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for JobAuditService using @DataJpaTest (H2 in-memory).
 *
 * Only the JPA layer is loaded; JobAuditService is imported manually.
 */
@DataJpaTest
@Import(JobAuditService.class)
@DisplayName("JobAuditService Tests")
class JobAuditServiceTest {

    @Autowired
    private JobAuditService jobAuditService;

    @Autowired
    private JobExecutionLogRepository logRepository;

    @AfterEach
    void cleanUp() {
        logRepository.deleteAll();
    }

    private JobExecutionLog savedLog(String jobName, Status status) {
        JobExecutionLog log = JobExecutionLog.start(jobName, "test");
        if (status == Status.SUCCESS) log.complete();
        else if (status == Status.FAILED) log.fail("error");
        return logRepository.save(log);
    }

    // ─── findAll ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("findAll should return all persisted logs")
    void findAllShouldReturnAllLogs() {
        savedLog("job-a", Status.SUCCESS);
        savedLog("job-b", Status.FAILED);

        List<JobExecutionLog> all = jobAuditService.findAll();
        assertThat(all).hasSize(2);
    }

    // ─── findByJobName ────────────────────────────────────────────────────────

    @Test
    @DisplayName("findByJobName should return only matching logs")
    void findByJobNameShouldFilter() {
        savedLog("job-x", Status.SUCCESS);
        savedLog("job-x", Status.FAILED);
        savedLog("job-y", Status.SUCCESS);

        List<JobExecutionLog> result = jobAuditService.findByJobName("job-x");
        assertThat(result).hasSize(2);
        assertThat(result).allMatch(l -> l.getJobName().equals("job-x"));
    }

    // ─── findByStatus ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("findByStatus should return only logs with matching status")
    void findByStatusShouldFilter() {
        savedLog("job-a", Status.SUCCESS);
        savedLog("job-b", Status.SUCCESS);
        savedLog("job-c", Status.FAILED);

        List<JobExecutionLog> successes = jobAuditService.findByStatus(Status.SUCCESS);
        assertThat(successes).hasSize(2);
    }

    // ─── findByDateRange ──────────────────────────────────────────────────────

    @Test
    @DisplayName("findByDateRange should return logs within the window")
    void findByDateRangeShouldFilter() {
        Instant before = Instant.now().minusSeconds(5);
        savedLog("range-job", Status.SUCCESS);
        Instant after = Instant.now().plusSeconds(5);

        List<JobExecutionLog> result = jobAuditService.findByDateRange(before, after);
        assertThat(result).isNotEmpty();
        assertThat(result).allMatch(l -> l.getJobName().equals("range-job"));
    }

    // ─── countSuccesses / countFailures ──────────────────────────────────────

    @Test
    @DisplayName("countSuccesses should count only SUCCESS logs")
    void countSuccessesShouldBeAccurate() {
        savedLog("count-job", Status.SUCCESS);
        savedLog("count-job", Status.SUCCESS);
        savedLog("count-job", Status.FAILED);

        assertThat(jobAuditService.countSuccesses("count-job")).isEqualTo(2);
    }

    @Test
    @DisplayName("countFailures should count only FAILED logs")
    void countFailuresShouldBeAccurate() {
        savedLog("fail-job", Status.SUCCESS);
        savedLog("fail-job", Status.FAILED);
        savedLog("fail-job", Status.FAILED);

        assertThat(jobAuditService.countFailures("fail-job")).isEqualTo(2);
    }

    // ─── getJobStats ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("getJobStats should return non-null stats map")
    void getJobStatsShouldReturnMap() {
        savedLog("stats-job", Status.SUCCESS);

        Map<String, Object> stats = jobAuditService.getJobStats();
        assertThat(stats).isNotNull();
    }

    // ─── deleteByJobName ──────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteByJobName should remove all logs for that job")
    void deleteByJobNameShouldRemoveLogs() {
        savedLog("del-job", Status.SUCCESS);
        savedLog("del-job", Status.FAILED);
        savedLog("keep-job", Status.SUCCESS);

        jobAuditService.deleteByJobName("del-job");

        assertThat(jobAuditService.findByJobName("del-job")).isEmpty();
        assertThat(jobAuditService.findByJobName("keep-job")).hasSize(1);
    }

    // ─── deleteAll ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteAll should remove every log record")
    void deleteAllShouldClearLogs() {
        savedLog("a", Status.SUCCESS);
        savedLog("b", Status.FAILED);

        jobAuditService.deleteAll();

        assertThat(jobAuditService.findAll()).isEmpty();
    }
}
