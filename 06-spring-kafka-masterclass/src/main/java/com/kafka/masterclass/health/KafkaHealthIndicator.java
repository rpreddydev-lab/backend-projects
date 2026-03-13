package com.kafka.masterclass.health;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.DescribeClusterResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Kafka Health Indicator — Concept: Production Health Checks
 *
 * Spring Boot Actuator's /actuator/health endpoint aggregates health checks
 * from all registered HealthIndicator beans.
 *
 * This custom indicator:
 *  1. Creates a short-lived AdminClient to query broker metadata
 *  2. Checks cluster ID and broker count
 *  3. Returns UP if at least one broker is reachable, DOWN otherwise
 *
 * Production health check strategy:
 *  - liveness:  Is the application running? (JVM alive, no deadlocks)
 *  - readiness: Can the application serve requests?
 *               This requires Kafka to be reachable (readiness check)
 *
 * Kubernetes:
 *  livenessProbe:  GET /actuator/health/liveness
 *  readinessProbe: GET /actuator/health/readiness (includes Kafka check)
 */
@Component("kafka")
public class KafkaHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(KafkaHealthIndicator.class);

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Override
    public Health health() {
        try (AdminClient admin = AdminClient.create(Map.of(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, "5000",
                AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, "5000"
        ))) {
            DescribeClusterResult cluster = admin.describeCluster();

            String clusterId    = cluster.clusterId().get(5, TimeUnit.SECONDS);
            int    brokerCount  = cluster.nodes().get(5, TimeUnit.SECONDS).size();
            String controllerId = cluster.controller().get(5, TimeUnit.SECONDS).idString();

            return Health.up()
                    .withDetail("clusterId",    clusterId)
                    .withDetail("brokerCount",  brokerCount)
                    .withDetail("controllerId", controllerId)
                    .withDetail("bootstrapServers", bootstrapServers)
                    .build();

        } catch (Exception e) {
            log.error("[HEALTH] Kafka health check failed: {}", e.getMessage());
            return Health.down()
                    .withDetail("error",            e.getMessage())
                    .withDetail("bootstrapServers", bootstrapServers)
                    .build();
        }
    }
}
