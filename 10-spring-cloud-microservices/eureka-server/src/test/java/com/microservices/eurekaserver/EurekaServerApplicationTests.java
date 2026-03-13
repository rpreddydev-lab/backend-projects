package com.microservices.eurekaserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * Verifies that the Eureka Server Spring context loads successfully.
 *
 * Spring Cloud areas exercised:
 *  - @EnableEurekaServer — Netflix Eureka Server autoconfiguration
 *  - Spring Security — CSRF/BasicAuth config
 *
 * Config Server import is suppressed. Eureka client is configured in
 * standalone mode (no peer registration) so no external infrastructure
 * is needed.
 */
@SpringBootTest
@TestPropertySource(properties = {
    // Disable Config Server import so the test doesn't need the config-server running
    "spring.config.import=",
    "spring.cloud.config.enabled=false",
    // Standalone Eureka — don't replicate, but keep client enabled so
    // EurekaServerAutoConfiguration can find ApplicationInfoManager
    "eureka.client.register-with-eureka=false",
    "eureka.client.fetch-registry=false",
    "eureka.client.serviceUrl.defaultZone=http://localhost:8761/eureka/",
    // Security credentials
    "spring.security.user.name=eurekauser",
    "spring.security.user.password=eurekapass",
    // Use a random port to avoid conflicts
    "server.port=0"
})
class EurekaServerApplicationTests {

    @Test
    void contextLoads() {
        // Spring context started successfully — Eureka Server is wired correctly
    }
}
