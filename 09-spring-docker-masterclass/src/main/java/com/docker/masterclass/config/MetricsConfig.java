package com.docker.masterclass.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Custom Prometheus Metrics Configuration.
 *
 * <p>Docker concept: Prometheus runs as a separate container in docker-compose.yml.
 * It scrapes metrics from the app container at:
 *   http://app:8080/actuator/prometheus
 * using the Docker service name "app" (Docker bridge network DNS).
 *
 * <p>Grafana (another container) reads from Prometheus as a data source.
 */
@Configuration
public class MetricsConfig {

    @Bean
    public Counter productCreatedCounter(MeterRegistry registry) {
        return Counter.builder("app.products.created")
                .description("Number of products created")
                .register(registry);
    }

    @Bean
    public Counter productDeletedCounter(MeterRegistry registry) {
        return Counter.builder("app.products.deleted")
                .description("Number of products soft-deleted")
                .register(registry);
    }

    @Bean
    public Timer productFetchTimer(MeterRegistry registry) {
        return Timer.builder("app.products.fetch.time")
                .description("Time taken to fetch products")
                .register(registry);
    }
}
