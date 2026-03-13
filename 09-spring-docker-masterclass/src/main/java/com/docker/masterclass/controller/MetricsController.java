package com.docker.masterclass.controller;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * MetricsController – teaches how custom Prometheus metrics work
 * in a Docker multi-container setup.
 *
 * <p>Flow:
 * <ol>
 *   <li>Spring Boot app (container "app") exposes /actuator/prometheus</li>
 *   <li>Prometheus container scrapes app:8080/actuator/prometheus every 15s</li>
 *   <li>Grafana container reads from prometheus:9090 as a data source</li>
 *   <li>All three communicate over the Docker bridge network by service name</li>
 * </ol>
 *
 * <pre>
 *   # Trigger counters
 *   POST /api/products          → increments app.products.created
 *   DELETE /api/products/{id}   → increments app.products.deleted
 *
 *   # See raw Prometheus metrics
 *   GET /actuator/prometheus
 *
 *   # See summary via this endpoint
 *   GET /api/metrics/summary
 * </pre>
 */
@RestController
@RequestMapping("/api/metrics")
public class MetricsController {

    private final MeterRegistry meterRegistry;
    private final Counter productCreatedCounter;
    private final Counter productDeletedCounter;
    private final Timer productFetchTimer;

    public MetricsController(MeterRegistry meterRegistry,
                             Counter productCreatedCounter,
                             Counter productDeletedCounter,
                             Timer productFetchTimer) {
        this.meterRegistry = meterRegistry;
        this.productCreatedCounter = productCreatedCounter;
        this.productDeletedCounter = productDeletedCounter;
        this.productFetchTimer = productFetchTimer;
    }

    /**
     * Returns a human-readable summary of key custom metrics.
     * Compare this with the raw /actuator/prometheus output.
     */
    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> summary() {
        Map<String, Object> metrics = new HashMap<>();
        metrics.put("app.products.created",        productCreatedCounter.count());
        metrics.put("app.products.deleted",        productDeletedCounter.count());
        metrics.put("app.products.fetch.time.mean", productFetchTimer.mean(java.util.concurrent.TimeUnit.MILLISECONDS) + " ms");
        metrics.put("app.products.fetch.time.max",  productFetchTimer.max(java.util.concurrent.TimeUnit.MILLISECONDS) + " ms");
        metrics.put("app.products.fetch.count",     productFetchTimer.count());
        metrics.put("scrape_endpoint", "GET /actuator/prometheus  (scraped by Prometheus container every 15s)");
        metrics.put("prometheus_url",  "http://localhost:9090  (docker-compose --profile monitoring)");
        metrics.put("grafana_url",     "http://localhost:3000   (admin/admin)");
        return ResponseEntity.ok(metrics);
    }
}
