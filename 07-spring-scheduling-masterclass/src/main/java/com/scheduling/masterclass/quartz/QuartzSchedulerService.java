package com.scheduling.masterclass.quartz;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.repository.JobExecutionLogRepository;
import org.quartz.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.Set;

/**
 * Service wrapping the Quartz Scheduler API.
 *
 * Demonstrates:
 *  - Programmatic job scheduling / rescheduling / deletion
 *  - JobDetail + Trigger construction
 *  - Checking scheduler state
 *  - Pausing / resuming triggers
 */
@Service
public class QuartzSchedulerService {

    private static final Logger log = LoggerFactory.getLogger(QuartzSchedulerService.class);

    private final Scheduler                scheduler;
    private final JobExecutionLogRepository logRepo;

    public QuartzSchedulerService(Scheduler scheduler, JobExecutionLogRepository logRepo) {
        this.scheduler = scheduler;
        this.logRepo   = logRepo;
    }

    /**
     * Schedule a one-time job to run immediately.
     */
    public void scheduleNow(Class<? extends Job> jobClass, String jobName, String group,
                            JobDataMap data) throws SchedulerException {
        JobDetail detail = JobBuilder.newJob(jobClass)
                .withIdentity(jobName, group)
                .usingJobData(data)
                .storeDurably()
                .build();

        Trigger trigger = TriggerBuilder.newTrigger()
                .withIdentity(jobName + "-trigger", group)
                .startNow()
                .build();

        if (scheduler.checkExists(detail.getKey())) {
            scheduler.deleteJob(detail.getKey());
        }
        scheduler.scheduleJob(detail, trigger);
        log.info("[Quartz] Scheduled one-time job '{}' in group '{}'", jobName, group);
    }

    /**
     * Schedule a recurring job with a cron expression.
     */
    public void scheduleCron(Class<? extends Job> jobClass, String jobName, String group,
                             String cronExpression, JobDataMap data) throws SchedulerException {
        JobDetail detail = JobBuilder.newJob(jobClass)
                .withIdentity(jobName, group)
                .usingJobData(data)
                .storeDurably()
                .build();

        CronTrigger trigger = TriggerBuilder.newTrigger()
                .withIdentity(jobName + "-trigger", group)
                .withSchedule(CronScheduleBuilder.cronSchedule(cronExpression))
                .build();

        if (scheduler.checkExists(detail.getKey())) {
            scheduler.deleteJob(detail.getKey());
        }
        scheduler.scheduleJob(detail, trigger);
        log.info("[Quartz] Scheduled cron job '{}' with expression '{}'", jobName, cronExpression);
    }

    /**
     * Schedule a recurring job with a fixed interval (simple trigger).
     */
    public void scheduleInterval(Class<? extends Job> jobClass, String jobName, String group,
                                  long intervalMs, int repeatCount, JobDataMap data)
            throws SchedulerException {
        JobDetail detail = JobBuilder.newJob(jobClass)
                .withIdentity(jobName, group)
                .usingJobData(data)
                .storeDurably()
                .build();

        SimpleScheduleBuilder schedule = repeatCount < 0
                ? SimpleScheduleBuilder.simpleSchedule()
                        .withIntervalInMilliseconds(intervalMs).repeatForever()
                : SimpleScheduleBuilder.simpleSchedule()
                        .withIntervalInMilliseconds(intervalMs).withRepeatCount(repeatCount);

        Trigger trigger = TriggerBuilder.newTrigger()
                .withIdentity(jobName + "-trigger", group)
                .startAt(new Date(System.currentTimeMillis() + intervalMs))
                .withSchedule(schedule)
                .build();

        if (scheduler.checkExists(detail.getKey())) {
            scheduler.deleteJob(detail.getKey());
        }
        scheduler.scheduleJob(detail, trigger);
        log.info("[Quartz] Scheduled interval job '{}' every {}ms", jobName, intervalMs);
    }

    public void pauseJob(String jobName, String group) throws SchedulerException {
        scheduler.pauseJob(new JobKey(jobName, group));
        log.info("[Quartz] Paused job '{}.{}'", group, jobName);
    }

    public void resumeJob(String jobName, String group) throws SchedulerException {
        scheduler.resumeJob(new JobKey(jobName, group));
        log.info("[Quartz] Resumed job '{}.{}'", group, jobName);
    }

    public void deleteJob(String jobName, String group) throws SchedulerException {
        scheduler.deleteJob(new JobKey(jobName, group));
        log.info("[Quartz] Deleted job '{}.{}'", group, jobName);
    }

    public boolean isJobScheduled(String jobName, String group) throws SchedulerException {
        return scheduler.checkExists(new JobKey(jobName, group));
    }

    public List<String> getAllJobNames() throws SchedulerException {
        return scheduler.getJobGroupNames().stream()
                .flatMap(group -> {
                    try {
                        return scheduler.getJobKeys(
                                org.quartz.impl.matchers.GroupMatcher.groupEquals(group))
                                .stream().map(JobKey::getName);
                    } catch (SchedulerException e) {
                        return java.util.stream.Stream.empty();
                    }
                })
                .toList();
    }

    public Scheduler getScheduler() { return scheduler; }
}
