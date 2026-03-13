package com.virtualthreads.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.TaskScheduler;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class VirtualThreadConfigTest {

    @Autowired(required = false)
    AsyncTaskExecutor virtualThreadExecutor;

    @Autowired(required = false)
    TaskScheduler taskScheduler;

    @Autowired
    Environment env;

    @Test
    void virtualThreadExecutor_beanExists() {
        assertThat(virtualThreadExecutor).isNotNull();
    }

    @Test
    void taskScheduler_beanExists() {
        assertThat(taskScheduler).isNotNull();
    }

    @Test
    void virtualThreadsEnabled_inProperties() {
        // Verify the property is set — Spring Boot 3.2+ uses this to configure Tomcat
        String enabled = env.getProperty("spring.threads.virtual.enabled");
        assertThat(enabled).isEqualTo("true");
    }

    @Test
    void virtualThreadExecutor_submitsTaskOnVirtualThread() throws Exception {
        java.util.concurrent.CompletableFuture<Boolean> isVirtual = new java.util.concurrent.CompletableFuture<>();
        virtualThreadExecutor.submit(() -> isVirtual.complete(Thread.currentThread().isVirtual()));
        assertThat(isVirtual.get()).isTrue();
    }
}
