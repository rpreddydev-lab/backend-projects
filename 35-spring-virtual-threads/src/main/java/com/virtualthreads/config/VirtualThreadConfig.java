package com.virtualthreads.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;

/**
 * Virtual-thread configuration.
 *
 * Spring Boot 3.2+ respects {@code spring.threads.virtual.enabled=true}, which
 * configures the Tomcat connector to use virtual threads automatically.
 *
 * This class goes further and wires virtual-thread executors for:
 *  - {@code @Async} methods
 *  - {@code @Scheduled} tasks
 */
@Configuration
@EnableAsync
@EnableScheduling
public class VirtualThreadConfig {

    /**
     * {@code @Async} executor backed by virtual threads.
     *
     * {@link SimpleAsyncTaskExecutor} creates a new thread per task.
     * On Java 21 with {@code setVirtualThreads(true)}, each task runs on a
     * dedicated virtual thread — cheap to create (≈1 µs vs ≈1 ms for platform threads).
     */
    @Primary
    @Bean(name = {"virtualThreadExecutor", "taskExecutor"})
    public AsyncTaskExecutor virtualThreadExecutor() {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("vt-async-");
        executor.setVirtualThreads(true);
        return executor;
    }

    /**
     * Task scheduler that runs {@code @Scheduled} callbacks on virtual threads.
     *
     * {@link SimpleAsyncTaskScheduler} is the Spring 6.1 scheduler designed
     * specifically to pair with virtual threads.
     */
    @Bean
    public SimpleAsyncTaskScheduler taskScheduler() {
        SimpleAsyncTaskScheduler scheduler = new SimpleAsyncTaskScheduler();
        scheduler.setVirtualThreads(true);
        scheduler.setThreadNamePrefix("vt-sched-");
        return scheduler;
    }
}
