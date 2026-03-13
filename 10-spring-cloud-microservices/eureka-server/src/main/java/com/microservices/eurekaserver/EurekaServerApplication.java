package com.microservices.eurekaserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * Netflix Eureka Discovery Server.
 *
 * <p>All microservices register with this server using {@code @EnableDiscoveryClient}.
 * Spring Cloud LoadBalancer and OpenFeign use the registry to resolve
 * logical service names (e.g. {@code order-service}) to real host:port pairs.
 *
 * <p><strong>Key Spring Cloud concepts demonstrated:</strong>
 * <ul>
 *   <li>Service registry — clients register on startup, heartbeat every 30s</li>
 *   <li>Self-preservation mode — Eureka stops evicting instances if &gt;85%
 *       of expected heartbeats are missing (protects against network partition)</li>
 *   <li>Peer replication — in production, run 2+ Eureka peers that replicate
 *       registry to each other for HA</li>
 * </ul>
 */
@SpringBootApplication
@EnableEurekaServer
public class EurekaServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(EurekaServerApplication.class, args);
    }
}
