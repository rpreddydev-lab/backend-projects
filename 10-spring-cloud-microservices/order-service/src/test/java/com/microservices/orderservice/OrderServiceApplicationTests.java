package com.microservices.orderservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.test.context.TestPropertySource;

/**
 * Verifies that the Order Service Spring context loads successfully.
 *
 * Spring Cloud areas exercised:
 *  - Spring Cloud Config Client — reads external config
 *  - Spring Cloud Netflix Eureka Client — service registration
 *  - Spring Cloud OpenFeign — inventory-service client
 *  - Spring Cloud LoadBalancer — load balancing for Feign
 *  - Resilience4j — CB, Retry, Bulkhead, TimeLimiter, RateLimiter
 *  - Spring Cloud Stream — Kafka binder (orderEvents-out-0)
 *  - Micrometer Tracing (Brave/Zipkin)
 *
 * Uses H2 in-memory DB, disables Config Server import,
 * Kafka, and Eureka to run without external infrastructure.
 * StreamBridge is mocked to prevent Kafka connection attempt.
 */
@SpringBootTest
@TestPropertySource(properties = {
    // Disable Config Server import
    "spring.config.import=",
    "spring.cloud.config.enabled=false",
    // Disable Eureka
    "eureka.client.enabled=false",
    "eureka.client.register-with-eureka=false",
    "eureka.client.fetch-registry=false",
    "spring.cloud.discovery.enabled=false",
    // Use H2 — Flyway already disabled in application.yml for H2
    "spring.datasource.url=jdbc:h2:mem:testorders;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    // Disable Kafka autoconfiguration (StreamBridge is mocked)
    "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration",
    "spring.cloud.bus.enabled=false",
    // Use random port
    "server.port=0"
})
class OrderServiceApplicationTests {

    // Mock StreamBridge so OrderService wires without needing a Kafka broker
    @MockBean
    StreamBridge streamBridge;

    @Test
    void contextLoads() {
        // Spring context started successfully — Order Service is wired correctly
    }
}
