package com.batchmaster.service;

import com.batchmaster.domain.BatchJobLog;
import com.batchmaster.repository.BatchJobLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.*;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service layer for launching, stopping, and querying batch jobs.
 * Demonstrates: programmatic job launching with JobParameters,
 * job status querying via JobExplorer, and stop via JobOperator.
 */
@Service
public class BatchJobService {

    private static final Logger log = LoggerFactory.getLogger(BatchJobService.class);
    private static final DateTimeFormatter PARAM_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Autowired private JobLauncher jobLauncher;
    @Autowired private JobExplorer jobExplorer;
    @Autowired private JobOperator jobOperator;
    @Autowired private JobRepository jobRepository;
    @Autowired private ApplicationContext applicationContext;
    @Autowired private BatchJobLogRepository batchJobLogRepository;

    /**
     * Launch a registered batch job by bean name.
     * Adds a unique {@code run.id} timestamp so the same job can be re-launched.
     */
    public JobExecution launchJob(String jobName, Map<String, String> extraParams) throws Exception {
        Job job = applicationContext.getBean(jobName, Job.class);

        JobParametersBuilder builder = new JobParametersBuilder()
                .addString("run.id", LocalDateTime.now().format(PARAM_FMT));

        if (extraParams != null) {
            extraParams.forEach(builder::addString);
        }

        JobParameters params = builder.toJobParameters();
        log.info("Launching job '{}' with params: {}", jobName, params);
        return jobLauncher.run(job, params);
    }

    /**
     * Stop a running job execution by executionId.
     */
    public boolean stopJob(Long executionId) throws Exception {
        return jobOperator.stop(executionId);
    }

    /**
     * Restart a FAILED job execution.
     */
    public Long restartJob(Long executionId) throws Exception {
        return jobOperator.restart(executionId);
    }

    /**
     * Get job execution details by ID.
     */
    public JobExecution getJobExecution(Long executionId) {
        return jobExplorer.getJobExecution(executionId);
    }

    /**
     * Get the most recent execution for a named job.
     */
    public JobExecution getLastJobExecution(String jobName) {
        JobInstance lastInstance = jobExplorer.getLastJobInstance(jobName);
        if (lastInstance == null) return null;
        return jobExplorer.getLastJobExecution(lastInstance);
    }

    /**
     * List all known job names from the Spring Batch meta-tables.
     */
    public List<String> getAllJobNames() {
        return jobExplorer.getJobNames();
    }

    /**
     * Get recent executions for a job.
     */
    public List<JobExecution> getJobExecutions(String jobName) {
        return jobExplorer.findJobInstancesByJobName(jobName, 0, 20).stream()
                .map(jobExplorer::getLastJobExecution)
                .filter(e -> e != null)
                .collect(Collectors.toList());
    }

    /**
     * List application-level job logs from batch_job_logs table.
     */
    public List<BatchJobLog> getJobLogs(String jobName) {
        if (jobName != null && !jobName.isBlank()) {
            return batchJobLogRepository.findByJobName(jobName);
        }
        return batchJobLogRepository.findAll();
    }

    /**
     * Get all registered job bean names from the application context.
     */
    public Set<String> getRegisteredJobNames() {
        return applicationContext.getBeansOfType(Job.class).keySet();
    }
}
