package com.redis.masterclass;

import com.redis.testcontainers.RedisContainer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Base class for all Spring Boot integration tests.
 *
 * Uses a singleton Testcontainers Redis container shared across ALL test
 * classes in the suite so that:
 *  - Redisson connection pool stays alive between test classes
 *  - Container start overhead is paid only once
 *  - No "ClosedChannelException" from stale connections
 */
@SpringBootTest(
        classes = RedisMasterclassApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    // Static initializer: propagate DOCKER_HOST to the forked test JVM
    // before Testcontainers attempts Docker discovery.
    static {
        String dockerHost = System.getenv("DOCKER_HOST");
        if (dockerHost == null || dockerHost.isBlank()) {
            System.setProperty("DOCKER_HOST", "unix:///var/run/docker.sock");
        }
        System.setProperty("TESTCONTAINERS_RYUK_DISABLED",
                System.getProperty("TESTCONTAINERS_RYUK_DISABLED", "true"));
    }

    // ── Singleton container ───────────────────────────────────────────────────
    // Container is started once and reused by all subclasses.
    // withReuse(true) tells Testcontainers not to stop it between test classes.
    static final RedisContainer REDIS;

    static {
        REDIS = new RedisContainer(DockerImageName.parse("redis:7.2-alpine"))
                .withExposedPorts(6379);
        REDIS.start();
    }

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.redis.host",     REDIS::getHost);
        registry.add("spring.redis.port",     () -> REDIS.getMappedPort(6379));
        registry.add("spring.redis.password", () -> "");

        // Point Redisson at the container's mapped port
        String address = "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
        registry.add("spring.redis.redisson.config",
                () -> "singleServerConfig:\n  address: \"" + address + "\"\n");
    }
}


