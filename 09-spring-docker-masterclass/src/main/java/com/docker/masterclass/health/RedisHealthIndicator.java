package com.docker.masterclass.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Custom Redis Health Indicator.
 *
 * <p>Docker concept: Spring Actuator's /actuator/health endpoint is used as
 * the HEALTHCHECK command in the Dockerfile and as the liveness/readiness
 * probe in Kubernetes manifests. This custom indicator contributes to that
 * composite health check.
 *
 * <pre>
 * HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
 *   CMD curl -f http://localhost:8080/actuator/health || exit 1
 * </pre>
 */
@Component("redis")
public class RedisHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(RedisHealthIndicator.class);
    private final RedisTemplate<String, Object> redisTemplate;

    public RedisHealthIndicator(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Health health() {
        try {
            String pong = redisTemplate.getConnectionFactory()
                    .getConnection()
                    .ping();
            return Health.up()
                    .withDetail("ping", pong)
                    .withDetail("info", "Redis container reachable via Docker network")
                    .build();
        } catch (Exception e) {
            log.error("Redis health check failed: {}", e.getMessage());
            return Health.down()
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }
}
