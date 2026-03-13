package com.docker.masterclass;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Base class for all Testcontainers integration tests.
 *
 * <p>Docker concept: Testcontainers starts REAL Docker containers
 * before tests run and tears them down afterwards. Your tests
 * run against the same database engine and cache you use in production.
 *
 * <p>Container lifecycle:
 * <ul>
 *   <li>{@code @Container} on a static field → one container shared across all tests in the class</li>
 *   <li>{@code @Container} on an instance field → new container per test method</li>
 *   <li>{@code @Testcontainers} + Ryuk → containers cleaned up automatically</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
public abstract class AbstractIntegrationTest {

    // ── PostgreSQL container ─────────────────────────────────
    // Static = shared across test methods in the same class (faster)
    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"))
                    .withDatabaseName("testdb")
                    .withUsername("testuser")
                    .withPassword("testpassword")
                    .withReuse(true);   // reuse container across test runs if unchanged

    // ── Redis container ──────────────────────────────────────
    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
                    .withExposedPorts(6379)
                    .withReuse(true);

    /**
     * Dynamically injects the random ports assigned by Testcontainers
     * into Spring's application context. This is how Testcontainers
     * connects Spring Boot to the randomly-ported containers.
     */
    @DynamicPropertySource
    static void overrideProperties(DynamicPropertyRegistry registry) {
        // PostgreSQL – Testcontainers assigns a random host port
        registry.add("spring.datasource.url",      POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username",  POSTGRES::getUsername);
        registry.add("spring.datasource.password",  POSTGRES::getPassword);

        // Redis – random port on localhost
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }
}
