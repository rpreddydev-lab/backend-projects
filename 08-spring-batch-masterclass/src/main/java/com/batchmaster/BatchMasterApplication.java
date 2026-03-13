package com.batchmaster;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

// NOTE: @EnableBatchProcessing is NOT used in Spring Boot 3.x —
// Spring Boot auto-configures Spring Batch via BatchAutoConfiguration.
@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
public class BatchMasterApplication {
    public static void main(String[] args) {
        SpringApplication.run(BatchMasterApplication.class, args);
    }
}
