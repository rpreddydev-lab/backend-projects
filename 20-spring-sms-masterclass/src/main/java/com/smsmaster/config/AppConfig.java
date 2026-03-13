package com.smsmaster.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Application-level beans: async thread pool executor.
 */
@Configuration
public class AppConfig {

    private final SmsProperties smsProperties;

    public AppConfig(SmsProperties smsProperties) {
        this.smsProperties = smsProperties;
    }

    @Bean("smsTaskExecutor")
    public Executor smsTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        int pool = smsProperties.getAsyncPoolSize();
        executor.setCorePoolSize(pool);
        executor.setMaxPoolSize(pool * 2);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("sms-async-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
