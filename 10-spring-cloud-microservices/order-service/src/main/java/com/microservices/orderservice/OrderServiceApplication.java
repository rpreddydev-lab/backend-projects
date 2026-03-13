package com.microservices.orderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Order Service — main entry point.
 *
 * <p><strong>Spring Cloud features enabled here:</strong>
 * <ul>
 *   <li>{@code @EnableDiscoveryClient} — registers with Eureka on startup,
 *       heartbeat every 30s. Feign and LoadBalancer use the registry.</li>
 *   <li>{@code @EnableFeignClients} — scans for {@code @FeignClient} interfaces
 *       and creates load-balanced HTTP clients for each.</li>
 *   <li>{@code @EnableScheduling} — the stuck-order sweeper runs on a cron.</li>
 * </ul>
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
@EnableScheduling
public class OrderServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
