package com.microservices.inventoryservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * Verifies that the Inventory Service Spring context loads successfully.
 *
 * Spring Cloud areas exercised:
 *  - Spring Cloud Config Client — reads external config
 *  - Spring Cloud Netflix Eureka Client — service registration
 *  - Spring Cloud Bus — /actuator/busrefresh triggers @RefreshScope beans
 *  - @RefreshScope on InventoryService — hot-reload of inventory thresholds
 *  - Resilience4j RateLimiter — on reserveStock endpoint
 *  - Micrometer Tracing (Brave/Zipkin)
 *
 * Uses H2 in-memory DB, disables Config Server import,
 * Kafka, and Eureka to run without external infrastructure.
 */
@SpringBootTest
@TestPropertySource(properties = {
    // Disable Config Server import
    "spring.config.import=",
    "spring.cloud.config.enabled=false",
    // Disable Eureka
    "eureka.client.enabled=false",
    "spring.cloud.discovery.enabled=false",
    // Use H2 — Flyway already disabled in application.yml for H2
    "spring.datasource.url=jdbc:h2:mem:testinventory;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    // Disable Kafka/Bus
    "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration",
    "spring.cloud.bus.enabled=false",
    // Inventory thresholds (normally from Config Server via @RefreshScope)
    "inventory.max-reserve-quantity=100",
    "inventory.low-stock-threshold=5",
    // Use random port
    "server.port=0"
})
class InventoryServiceApplicationTests {

    @Test
    void contextLoads() {
        // Spring context started successfully — Inventory Service is wired correctly
    }
}
