package com.microservices.inventoryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Inventory Service.
 *
 * <p>Called by order-service via Feign for stock checks and reservations.
 *
 * <p><strong>Spring Cloud Bus live-reload demo:</strong>
 * When the config-server receives {@code POST /actuator/busrefresh},
 * it broadcasts a {@code RefreshRemoteApplicationEvent} via Kafka.
 * All beans annotated with {@code @RefreshScope} in this service
 * (e.g. max-reserve-quantity thresholds loaded from Config Server)
 * are destroyed and recreated with the new config — without restart.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class InventoryServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(InventoryServiceApplication.class, args);
    }
}
