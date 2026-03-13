package com.scheduling.masterclass.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/**
 * Scheduling configuration.
 *
 * Demonstrates:
 *  - SchedulingConfigurer to set a custom TaskScheduler for @Scheduled tasks
 *  - ThreadPoolTaskScheduler for concurrent @Scheduled methods
 *  - Exposes TaskScheduler as a bean for DynamicSchedulerService
 *
 * Without this config, Spring uses a single-threaded executor — meaning
 * @Scheduled tasks run sequentially. With ThreadPoolTaskScheduler,
 * multiple @Scheduled tasks can run in parallel.
 */
@Configuration
public class SchedulingConfig implements SchedulingConfigurer {

    @Bean
    public TaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(5);
        scheduler.setThreadNamePrefix("scheduler-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(10);
        scheduler.setErrorHandler(ex ->
                org.slf4j.LoggerFactory.getLogger(SchedulingConfig.class)
                        .error("Unhandled error in @Scheduled task", ex));
        return scheduler;
    }

    /**
     * Wire our custom TaskScheduler into the @Scheduled infrastructure.
     * Without this, @Scheduled uses its own single-threaded default.
     */
    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.setTaskScheduler(taskScheduler());
    }
}
