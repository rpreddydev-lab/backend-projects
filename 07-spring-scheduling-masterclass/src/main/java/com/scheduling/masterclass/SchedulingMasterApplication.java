package com.scheduling.masterclass;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Boot Scheduling Masterclass.
 *
 * Covers:
 *  - @Scheduled (fixedRate, fixedDelay, cron, initialDelay)
 *  - TaskScheduler — dynamic scheduling at runtime
 *  - Quartz — persistent, clustered, database-backed scheduling
 *  - @Async — non-blocking background task execution
 *  - Conditional scheduling — enable/disable via properties
 *  - Job execution tracking — audit log with JPA
 *  - REST API to manage Quartz triggers at runtime
 */
@SpringBootApplication
@EnableScheduling
@EnableAsync
public class SchedulingMasterApplication {

    public static void main(String[] args) {
        SpringApplication.run(SchedulingMasterApplication.class, args);
    }
}
