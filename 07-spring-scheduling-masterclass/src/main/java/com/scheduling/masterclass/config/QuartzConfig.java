package com.scheduling.masterclass.config;

import com.scheduling.masterclass.quartz.DataCleanupJob;
import com.scheduling.masterclass.quartz.ReportGenerationJob;
import org.quartz.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Quartz configuration.
 *
 * Demonstrates:
 *  - Defining JobDetail beans (job class + durable + job data)
 *  - Defining Trigger beans (CronTrigger, SimpleTrigger)
 *  - Spring auto-wires JobDetail + Trigger beans into Quartz Scheduler at startup
 *  - Stateful job (DataCleanupJob) keeps runCount across executions
 *
 * Jobs are scheduled on startup; QuartzSchedulerService allows runtime scheduling.
 */
@Configuration
public class QuartzConfig {

    // ─── Report Generation Job ──────────────────────────────────────────────

    /**
     * JobDetail for the ReportGenerationJob.
     * .storeDurably() → job persists even if no trigger is associated.
     */
    @Bean
    public JobDetail reportGenerationJobDetail() {
        return JobBuilder.newJob(ReportGenerationJob.class)
                .withIdentity("reportGenerationJob", "reportGroup")
                .withDescription("Generates periodic reports")
                .usingJobData("reportType", "DAILY_SUMMARY")
                .storeDurably()
                .build();
    }

    /**
     * CronTrigger for ReportGenerationJob — every 5 minutes.
     * In tests the Quartz scheduler is in-memory; this trigger fires every minute
     * because the test application.yml overrides quartz properties.
     */
    @Bean
    public Trigger reportGenerationTrigger(JobDetail reportGenerationJobDetail) {
        return TriggerBuilder.newTrigger()
                .forJob(reportGenerationJobDetail)
                .withIdentity("reportGenerationTrigger", "reportGroup")
                .withDescription("Fires the report generation job every 5 minutes")
                .withSchedule(CronScheduleBuilder.cronSchedule("0 0/5 * * * ?"))
                .build();
    }

    // ─── Data Cleanup Job ───────────────────────────────────────────────────

    /**
     * JobDetail for the DataCleanupJob.
     * DataCleanupJob is annotated with @PersistJobDataAfterExecution,
     * so runCount is persisted in the JobDataMap between executions.
     */
    @Bean
    public JobDetail dataCleanupJobDetail() {
        JobDataMap jobDataMap = new JobDataMap();
        jobDataMap.put(DataCleanupJob.RUN_COUNT_KEY, 0);

        return JobBuilder.newJob(DataCleanupJob.class)
                .withIdentity("dataCleanupJob", "cleanupGroup")
                .withDescription("Performs periodic data cleanup (stateful)")
                .usingJobData(jobDataMap)
                .storeDurably()
                .build();
    }

    /**
     * SimpleTrigger for DataCleanupJob — fires once per hour.
     * repeatCount = SimpleTrigger.REPEAT_INDEFINITELY → runs forever.
     */
    @Bean
    public Trigger dataCleanupTrigger(JobDetail dataCleanupJobDetail) {
        return TriggerBuilder.newTrigger()
                .forJob(dataCleanupJobDetail)
                .withIdentity("dataCleanupTrigger", "cleanupGroup")
                .withDescription("Fires the data cleanup job every hour")
                .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                        .withIntervalInHours(1)
                        .repeatForever())
                .startNow()
                .build();
    }
}
