package com.scheduling.masterclass.service;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.repository.JobExecutionLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service for querying and managing JobExecutionLog audit records.
 */
@Service
@Transactional(readOnly = true)
public class JobAuditService {

    private static final Logger log = LoggerFactory.getLogger(JobAuditService.class);

    private final JobExecutionLogRepository repo;

    public JobAuditService(JobExecutionLogRepository repo) {
        this.repo = repo;
    }

    public List<JobExecutionLog> findAll() {
        return repo.findAll();
    }

    public List<JobExecutionLog> findByJobName(String jobName) {
        return repo.findByJobNameOrderByStartedAtDesc(jobName);
    }

    public List<JobExecutionLog> findByStatus(JobExecutionLog.Status status) {
        return repo.findByStatus(status);
    }

    public List<JobExecutionLog> findByDateRange(Instant from, Instant to) {
        return repo.findByStartedAtBetweenOrderByStartedAtDesc(from, to);
    }

    public long countSuccesses(String jobName) {
        return repo.countByJobNameAndStatus(jobName, JobExecutionLog.Status.SUCCESS);
    }

    public long countFailures(String jobName) {
        return repo.countByJobNameAndStatus(jobName, JobExecutionLog.Status.FAILED);
    }

    /**
     * Returns a summary map: jobName -> {successCount, failCount, avgDurationMs}.
     */
    public Map<String, Object> getJobStats() {
        return repo.findJobStats().stream().collect(Collectors.toMap(
                row -> (String) row[0],
                row -> Map.of(
                        "executions", row[1],
                        "avgDurationMs", row[2] != null ? row[2] : 0
                )
        ));
    }

    @Transactional
    public void deleteByJobName(String jobName) {
        repo.deleteByJobName(jobName);
        log.info("Deleted audit log for job '{}'", jobName);
    }

    @Transactional
    public void deleteAll() {
        repo.deleteAll();
        log.info("Deleted all job audit logs");
    }
}
