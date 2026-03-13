package com.microservices.configserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

/**
 * Verifies that the Config Server Spring context loads successfully.
 *
 * Spring Cloud areas exercised:
 *  - @EnableConfigServer — Config Server autoconfiguration
 *  - Spring Security — BasicAuthSecurityConfiguration
 *
 * The 'native' profile tells Spring Cloud Config Server to use the
 * filesystem/classpath backend rather than requiring a git URI.
 * Kafka, Eureka registration are suppressed so the test runs without
 * any external infrastructure.
 */
@SpringBootTest
@ActiveProfiles("native")
@TestPropertySource(properties = {
    // Use native/classpath backend — no git repo needed
    "spring.cloud.config.server.native.search-locations=classpath:/config-repo",
    // Disable Kafka (Cloud Bus transport) during tests
    "spring.cloud.bus.enabled=false",
    "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration",
    // Disable Eureka registration
    "eureka.client.enabled=false",
    "spring.cloud.discovery.enabled=false",
    // Provide a dummy encryption key so the EncryptionAutoConfiguration passes
    "encrypt.key=test-encrypt-key-32chars-padding!",
    // Security credentials
    "spring.security.user.name=testuser",
    "spring.security.user.password=testpass"
})
class ConfigServerApplicationTests {

    @Test
    void contextLoads() {
        // Spring context started successfully — Config Server is wired correctly
    }
}
