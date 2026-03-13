package com.fileupload.config;

import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.multipart.MultipartResolver;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;

import java.util.concurrent.Executor;

/**
 * Application-level configuration:
 * <ul>
 *   <li>Custom async thread pool for {@code @Async} methods</li>
 *   <li>Custom async exception handler</li>
 *   <li>Standard multipart resolver</li>
 * </ul>
 */
@Configuration
public class AppConfig implements AsyncConfigurer {

    /**
     * Thread pool used for all {@code @Async} tasks in this application.
     * <p>Core=4, Max=20, Queue=100 — tuned for file I/O workloads.</p>
     */
    @Override
    @Bean(name = "taskExecutor")
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(20);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("file-async-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }

    /**
     * Logs any exception thrown from an {@code @Async void} method.
     */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
            org.slf4j.LoggerFactory.getLogger(AppConfig.class)
                .error("Unhandled exception in @Async method '{}': {}", method.getName(), ex.getMessage(), ex);
    }

    /**
     * Explicit multipart resolver — delegates to Servlet 3.0 container multipart support.
     * Actual size limits are configured via {@code spring.servlet.multipart.*} in application.yml.
     */
    @Bean
    public MultipartResolver multipartResolver() {
        return new StandardServletMultipartResolver();
    }
}
