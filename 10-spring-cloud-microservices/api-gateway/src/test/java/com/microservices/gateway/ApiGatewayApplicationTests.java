package com.microservices.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

/**
 * Verifies that the API Gateway Spring context loads successfully.
 *
 * Spring Cloud areas exercised:
 *  - Spring Cloud Gateway — reactive route definitions, filters
 *  - Spring Cloud LoadBalancer — lb:// URI scheme
 *  - Spring Cloud Circuit Breaker (Resilience4j Reactor)
 *  - Redis rate limiter bean
 *  - JWT authentication filter
 *  - Request logging filter
 *
 * Redis, Eureka registration, and Config Server are suppressed so the test
 * runs without any external infrastructure.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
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
    // Disable Gateway discovery locator (needs ReactiveDiscoveryClient)
    "spring.cloud.gateway.discovery.locator.enabled=false",
    // JWT secret for JwtAuthenticationFilter
    "app.jwt.secret=test-secret-key-32chars-padding!!",
    "app.jwt.expiry-ms=3600000"
})
class ApiGatewayApplicationTests {

    @Test
    void contextLoads() {
        // Spring context started successfully — Gateway is wired correctly
    }
}
