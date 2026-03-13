package com.docker.masterclass;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Boot Docker Masterclass Application
 *
 * <p>This application demonstrates every major Docker concept with Spring Boot:
 * <ul>
 *   <li>Multi-stage Dockerfile for lean production images</li>
 *   <li>Docker Compose for local dev (app + postgres + redis + nginx + monitoring)</li>
 *   <li>Environment variable injection via Spring profiles (local / docker / prod)</li>
 *   <li>Health checks exposed via Spring Actuator</li>
 *   <li>Prometheus metrics scraped by the monitoring stack</li>
 *   <li>Redis caching to demonstrate container-to-container networking</li>
 *   <li>Testcontainers for true integration tests against real containers</li>
 *   <li>Jib & Buildpacks for daemon-less image builds</li>
 * </ul>
 */
@SpringBootApplication
@EnableCaching
@EnableScheduling
public class DockerMasterclassApplication {

    public static void main(String[] args) {
        SpringApplication.run(DockerMasterclassApplication.class, args);
    }
}
