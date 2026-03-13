package com.batchmaster.listener;

import com.batchmaster.domain.BatchJobLog;
import com.batchmaster.repository.BatchJobLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Logs job start/end to the application-level batch_job_logs table.
 * Demonstrates: JobExecutionListener with @BeforeJob / @AfterJob.
 */
@Component
public class JobExecutionLoggingListener implements JobExecutionListener {

    private static final Logger log = LoggerFactory.getLogger(JobExecutionLoggingListener.class);

    @Autowired
    private BatchJobLogRepository batchJobLogRepository;

    @Override
    public void beforeJob(JobExecution jobExecution) {
        log.info(">>> JOB STARTING: {} | executionId={} | params={}",
                jobExecution.getJobInstance().getJobName(),
                jobExecution.getId(),
                jobExecution.getJobParameters());

        BatchJobLog jobLog = new BatchJobLog();
        jobLog.setJobName(jobExecution.getJobInstance().getJobName());
        jobLog.setJobExecutionId(jobExecution.getId());
        jobLog.setStatus("STARTED");
        jobLog.setJobParameters(jobExecution.getJobParameters().toString());
        jobLog.setStartedAt(Instant.now());
        batchJobLogRepository.save(jobLog);
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        log.info("<<< JOB FINISHED: {} | status={} | exitCode={}",
                jobExecution.getJobInstance().getJobName(),
                jobExecution.getStatus(),
                jobExecution.getExitStatus().getExitCode());

        batchJobLogRepository.findByJobExecutionId(jobExecution.getId())
                .ifPresent(jobLog -> {
                    jobLog.setStatus(jobExecution.getStatus().name());

                    // Aggregate step metrics
                    jobExecution.getStepExecutions().forEach(step -> {
                        jobLog.setReadCount(orZero(jobLog.getReadCount()) + step.getReadCount());
                        jobLog.setWriteCount(orZero(jobLog.getWriteCount()) + step.getWriteCount());
                        jobLog.setSkipCount(orZero(jobLog.getSkipCount()) + step.getSkipCount());
                        jobLog.setFilterCount(orZero(jobLog.getFilterCount()) + step.getFilterCount());
                        jobLog.setCommitCount(orZero(jobLog.getCommitCount()) + step.getCommitCount());
                        jobLog.setRollbackCount(orZero(jobLog.getRollbackCount()) + step.getRollbackCount());
                    });

                    Instant now = Instant.now();
                    jobLog.setCompletedAt(now);
                    if (jobLog.getStartedAt() != null) {
                        jobLog.setDurationMs(now.toEpochMilli() - jobLog.getStartedAt().toEpochMilli());
                    }

                    if (jobExecution.getExitStatus() != null) {
                        jobLog.setExitDescription(jobExecution.getExitStatus().getExitDescription());
                    }

                    batchJobLogRepository.save(jobLog);
                });
    }

    private static long orZero(Long value) {
        return value == null ? 0L : value;
    }
}
