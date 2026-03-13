package com.emailmaster;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Boot Email Masterclass
 *
 * <p>Areas covered:
 * <ul>
 *   <li>Simple text email</li>
 *   <li>HTML email</li>
 *   <li>Thymeleaf template emails (welcome, password-reset, order-confirmation, notification)</li>
 *   <li>Email with file attachments (inline + regular)</li>
 *   <li>Bulk / batch email sending</li>
 *   <li>Async email dispatch with @Async + CompletableFuture</li>
 *   <li>Retry on failure with Spring Retry (@Retryable)</li>
 *   <li>Scheduled retry of failed emails (@Scheduled)</li>
 *   <li>Email audit log (JPA / PostgreSQL)</li>
 *   <li>Actuator health indicator for mail server</li>
 *   <li>Micrometer metrics (sent count, failure rate, latency)</li>
 *   <li>CC / BCC / Reply-To support</li>
 *   <li>Rate limiting (leaky-bucket per sender)</li>
 * </ul>
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
@EnableRetry
@ConfigurationPropertiesScan
public class EmailMasterclassApplication {
    public static void main(String[] args) {
        SpringApplication.run(EmailMasterclassApplication.class, args);
    }
}
