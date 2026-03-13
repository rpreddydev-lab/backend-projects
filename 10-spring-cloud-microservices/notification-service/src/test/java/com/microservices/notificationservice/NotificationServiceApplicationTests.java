package com.microservices.notificationservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

/**
 * Verifies that the Notification Service Spring context loads successfully.
 *
 * Spring Cloud areas exercised:
 *  - Spring Cloud Config Client — reads external config
 *  - Spring Cloud Netflix Eureka Client — service registration
 *  - Spring Cloud Stream (Kafka binder) — functional Consumer<> beans
 *  - Spring Cloud Bus — /actuator/busrefresh triggers @RefreshScope beans
 *  - @RefreshScope on NotificationService — hot-reload of email templates
 *  - Micrometer Tracing (Brave/Zipkin)
 *
 * JavaMailSender is mocked so no SMTP server is needed.
 * Kafka, Eureka, and Config Server are disabled so no external
 * infrastructure is required.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
    // Disable Config Server import
    "spring.config.import=",
    "spring.cloud.config.enabled=false",
    // Disable Eureka
    "eureka.client.enabled=false",
    "eureka.client.register-with-eureka=false",
    "eureka.client.fetch-registry=false",
    "spring.cloud.discovery.enabled=false",
    // Disable Kafka autoconfiguration and mail health contributor
    // (mail health contributor tries to collect JavaMailSender beans, but we have a mock)
    "spring.autoconfigure.exclude=" +
        "org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration," +
        "org.springframework.boot.actuate.autoconfigure.mail.MailHealthContributorAutoConfiguration",
    "spring.cloud.bus.enabled=false",
    "spring.cloud.stream.enabled=false",
    // Email templates (normally from Config Server via @RefreshScope)
    // Use plain strings — avoid #{} which would be parsed as SpEL
    "notification.email.order-placed-subject=Order placed successfully",
    "notification.email.order-cancelled-subject=Order cancelled",
    "notification.email.from=noreply@test.com",
    // Use random port
    "server.port=0"
})
class NotificationServiceApplicationTests {

    // Provide a mock JavaMailSender so NotificationService (@RefreshScope) can be wired
    // without needing a real SMTP server (MailHog) running
    @MockBean
    JavaMailSender javaMailSender;

    @Test
    void contextLoads() {
        // Spring context started successfully — Notification Service is wired correctly
    }
}
