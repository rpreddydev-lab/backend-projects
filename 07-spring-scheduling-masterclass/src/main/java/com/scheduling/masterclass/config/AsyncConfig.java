package com.scheduling.masterclass.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Arrays;
import java.util.concurrent.Executor;

/**
 * Configures the thread pool for @Async and @Scheduled tasks.
 *
 * Demonstrates:
 *  - ThreadPoolTaskExecutor configuration (core/max/queue/prefix)
 *  - AsyncUncaughtExceptionHandler for void @Async failures
 *  - Separate executor beans for different task types
 */
@Configuration
public class AsyncConfig implements AsyncConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AsyncConfig.class);

    /**
     * Default executor used by @Async("taskExecutor").
     * Also the default if no qualifier is specified.
     */
    @Bean(name = "taskExecutor")
    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("async-task-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * Handles exceptions thrown by @Async void methods.
     * (CompletableFuture exceptions propagate to the caller naturally.)
     */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
            log.error("[async] Uncaught exception in void @Async method '{}' with params {}: {}",
                    method.getName(), Arrays.toString(params), ex.getMessage(), ex);
    }

    /**
     * A dedicated executor for scheduled jobs — separates scheduling thread pool
     * from general async processing.
     */
    @Bean(name = "schedulingExecutor")
    public ThreadPoolTaskExecutor schedulingExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(5);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("scheduled-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }
}
