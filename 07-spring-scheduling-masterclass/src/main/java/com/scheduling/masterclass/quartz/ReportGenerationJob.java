package com.scheduling.masterclass.quartz;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.repository.JobExecutionLogRepository;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.quartz.QuartzJobBean;
import org.springframework.stereotype.Component;

/**
 * Quartz job that simulates a report generation task.
 *
 * Demonstrates:
 *  - QuartzJobBean (Spring-aware) vs raw Job interface
 *  - JobDataMap for passing parameters to the job
 *  - Stateless job (default) — each execution gets a fresh instance
 *  - Audit logging via JobExecutionLog
 */
@Component
public class ReportGenerationJob extends QuartzJobBean {

    private static final Logger log = LoggerFactory.getLogger(ReportGenerationJob.class);

    // Injected by Spring via AutowireCapableBeanFactory in QuartzConfig
    private final JobExecutionLogRepository logRepository;

    public ReportGenerationJob(JobExecutionLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    @Override
    protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
        String reportType = context.getMergedJobDataMap().getString("reportType");
        String jobName    = context.getJobDetail().getKey().getName();

        JobExecutionLog audit = JobExecutionLog.start(jobName,
                Thread.currentThread().getName());
        logRepository.save(audit);

        try {
            log.info("[Quartz] ReportGenerationJob executing: reportType={}", reportType);
            // Simulate report generation (e.g. query DB, write CSV)
            Thread.sleep(100);
            log.info("[Quartz] ReportGenerationJob completed: reportType={}", reportType);
            audit.complete();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            audit.fail("Interrupted: " + e.getMessage());
            throw new JobExecutionException(e);
        } catch (Exception e) {
            audit.fail(e.getMessage());
            throw new JobExecutionException(e);
        } finally {
            logRepository.save(audit);
        }
    }
}
