package com.redis.masterclass.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Properties;

/**
 * RedisHealthIndicator — Concept: Custom Health Check
 *
 * Spring Boot Actuator exposes /actuator/health which aggregates all registered
 * HealthIndicators. This custom indicator provides rich Redis diagnostics:
 *
 *   - PING round-trip (basic connectivity)
 *   - Redis server version
 *   - Connected clients count
 *   - Used memory (human-readable)
 *   - Uptime in seconds
 *   - Keyspace stats (total keys, expired, evicted)
 *   - Replication role (master/slave)
 *
 * The default Spring Data Redis health indicator only does PING.
 * This provides much richer INFO-based diagnostics for production dashboards.
 *
 * Accessible at: GET /actuator/health/redis
 * (since management.endpoints.web.exposure.include=health,metrics,prometheus)
 */
@Component("redisDetailedHealth")
public class RedisHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(RedisHealthIndicator.class);

    private final RedisTemplate<String, Object> redisTemplate;

    public RedisHealthIndicator(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Health health() {
        try {
            // 1. PING
            String pong = redisTemplate.getConnectionFactory()
                    .getConnection()
                    .ping();

            if (!"PONG".equalsIgnoreCase(pong)) {
                return Health.down()
                        .withDetail("ping", "FAILED - received: " + pong)
                        .build();
            }

            // 2. Gather INFO sections
            Properties serverInfo  = getInfoSection("server");
            Properties clientsInfo = getInfoSection("clients");
            Properties memoryInfo  = getInfoSection("memory");
            Properties statsInfo   = getInfoSection("stats");
            Properties replInfo    = getInfoSection("replication");
            Properties keyspaceInfo = getInfoSection("keyspace");

            return Health.up()
                    .withDetail("ping", "PONG")
                    .withDetail("redis_version",     prop(serverInfo,  "redis_version",     "unknown"))
                    .withDetail("uptime_seconds",    prop(serverInfo,  "uptime_in_seconds", "unknown"))
                    .withDetail("connected_clients", prop(clientsInfo, "connected_clients", "unknown"))
                    .withDetail("used_memory_human", prop(memoryInfo,  "used_memory_human", "unknown"))
                    .withDetail("used_memory_rss",   prop(memoryInfo,  "used_memory_rss",   "unknown"))
                    .withDetail("mem_fragmentation_ratio", prop(memoryInfo, "mem_fragmentation_ratio", "unknown"))
                    .withDetail("total_commands_processed", prop(statsInfo, "total_commands_processed", "0"))
                    .withDetail("expired_keys",      prop(statsInfo,   "expired_keys",      "0"))
                    .withDetail("evicted_keys",      prop(statsInfo,   "evicted_keys",      "0"))
                    .withDetail("keyspace_hits",     prop(statsInfo,   "keyspace_hits",     "0"))
                    .withDetail("keyspace_misses",   prop(statsInfo,   "keyspace_misses",   "0"))
                    .withDetail("role",              prop(replInfo,    "role",              "unknown"))
                    .withDetail("connected_slaves",  prop(replInfo,    "connected_slaves",  "0"))
                    .withDetail("keyspace",          keyspaceInfo != null ? keyspaceInfo.toString() : "n/a")
                    .build();

        } catch (Exception e) {
            log.error("[HEALTH] Redis health check failed: {}", e.getMessage());
            return Health.down()
                    .withDetail("error", e.getMessage())
                    .withException(e)
                    .build();
        }
    }

    private Properties getInfoSection(String section) {
        try {
            return redisTemplate.getConnectionFactory()
                    .getConnection()
                    .serverCommands()
                    .info(section);
        } catch (Exception e) {
            log.warn("[HEALTH] Could not get INFO {}: {}", section, e.getMessage());
            return null;
        }
    }

    private String prop(Properties props, String key, String defaultValue) {
        if (props == null) return defaultValue;
        String val = props.getProperty(key);
        return val != null ? val.trim() : defaultValue;
    }
}
