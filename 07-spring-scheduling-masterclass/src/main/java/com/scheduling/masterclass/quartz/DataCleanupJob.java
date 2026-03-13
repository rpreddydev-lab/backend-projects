package com.scheduling.masterclass.quartz;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.repository.JobExecutionLogRepository;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.quartz.PersistJobDataAfterExecution;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.quartz.QuartzJobBean;
import org.springframework.stereotype.Component;

/**
 * Stateful Quartz job — demonstrates @PersistJobDataAfterExecution.
 *
 * Demonstrates:
 *  - @PersistJobDataAfterExecution — JobDataMap changes survive across executions
 *  - @DisallowConcurrentExecution  — only one instance runs at a time
 *  - Incrementing a run counter stored in JobDataMap
 */
@Component
@PersistJobDataAfterExecution
@DisallowConcurrentExecution
public class DataCleanupJob extends QuartzJobBean {

    private static final Logger log = LoggerFactory.getLogger(DataCleanupJob.class);
    public  static final String RUN_COUNT_KEY = "runCount";

    private final JobExecutionLogRepository logRepository;

    public DataCleanupJob(JobExecutionLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    @Override
    protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
        String jobName = context.getJobDetail().getKey().getName();

        // Read persisted state from JobDataMap
        int runCount = context.getJobDetail().getJobDataMap().getInt(RUN_COUNT_KEY);
        runCount++;
        context.getJobDetail().getJobDataMap().put(RUN_COUNT_KEY, runCount);

        JobExecutionLog audit = JobExecutionLog.start(jobName,
                Thread.currentThread().getName());
        logRepository.save(audit);

        try {
            log.info("[Quartz] DataCleanupJob run #{} — cleaning old records", runCount);
            // Simulate cleanup work
            Thread.sleep(50);
            audit.complete();
            log.info("[Quartz] DataCleanupJob run #{} — done", runCount);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            audit.fail("Interrupted");
            throw new JobExecutionException(e);
        } finally {
            logRepository.save(audit);
        }
    }
}
