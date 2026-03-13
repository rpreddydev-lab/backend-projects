package com.microservices.configserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Spring Cloud Config Server
 *
 * <p>Central configuration hub for all microservices. Each service fetches its
 * configuration from this server on startup via:
 * <pre>
 *   GET /{service-name}/{profile}
 *   GET /{service-name}-{profile}.yml
 * </pre>
 *
 * <p><strong>Spring Cloud areas demonstrated:</strong>
 * <ul>
 *   <li>{@code @EnableConfigServer} — turns this into a config server</li>
 *   <li>Git backend — reads YAML files from {@code config-repo/} classpath directory</li>
 *   <li>Encryption — {@code /encrypt} / {@code /decrypt} endpoints with symmetric key</li>
 *   <li>Spring Cloud Bus — {@code POST /actuator/busrefresh} broadcasts refresh to
 *       all subscribed clients via Kafka, so no per-instance curl needed</li>
 * </ul>
 */
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
