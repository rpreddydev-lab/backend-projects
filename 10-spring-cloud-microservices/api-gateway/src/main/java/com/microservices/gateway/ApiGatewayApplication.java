package com.microservices.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Spring Cloud Gateway — reactive API gateway.
 *
 * <p><strong>Spring Cloud areas demonstrated:</strong>
 * <ul>
 *   <li><b>Spring Cloud Gateway</b> — reactive routing on top of Project Reactor/Netty</li>
 *   <li><b>LoadBalancer</b> — {@code lb://service-name} URIs resolved via Eureka</li>
 *   <li><b>Resilience4j circuit breaker filter</b> — fallback route when downstream is unhealthy</li>
 *   <li><b>Redis rate limiter</b> — token-bucket per user key stored in Redis</li>
 *   <li><b>JWT auth filter</b> — validates Bearer token before routing</li>
 *   <li><b>Config client</b> — routes and filter config hot-reloaded from Config Server</li>
 *   <li><b>Cloud Bus</b> — receives refresh events and reloads routes</li>
 * </ul>
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
