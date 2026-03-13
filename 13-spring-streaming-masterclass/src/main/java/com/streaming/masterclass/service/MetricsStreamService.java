package com.streaming.masterclass.service;

import com.streaming.masterclass.domain.MetricDataPoint;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.Random;

/**
 * Streams live system metrics (CPU, memory, request rate, etc.).
 *
 * Demonstrates:
 *  - Flux.merge() to combine multiple metric streams into one
 *  - Flux.interval() + map for periodic data generation
 *  - onBackpressureBuffer()/onBackpressureDrop()
 */
@Service
public class MetricsStreamService {

    private final Random random = new Random();

    /**
     * Returns a merged Flux of all system metrics at the given interval.
     * Demonstrates: Flux.merge for combining independent streams.
     */
    public Flux<MetricDataPoint> streamAllMetrics(Duration interval) {
        return Flux.merge(
                streamCpuUsage(interval),
                streamMemoryUsage(interval),
                streamRequestRate(interval),
                streamErrorRate(interval)
        );
    }

    public Flux<MetricDataPoint> streamCpuUsage(Duration interval) {
        return Flux.interval(interval)
                .map(t -> new MetricDataPoint("cpu.usage",
                        20 + random.nextDouble() * 60, "%"));
    }

    public Flux<MetricDataPoint> streamMemoryUsage(Duration interval) {
        return Flux.interval(interval)
                .map(t -> new MetricDataPoint("memory.used",
                        512 + random.nextDouble() * 1536, "MB"));
    }

    public Flux<MetricDataPoint> streamRequestRate(Duration interval) {
        return Flux.interval(interval)
                .map(t -> new MetricDataPoint("http.requests.per.sec",
                        100 + random.nextDouble() * 900, "req/s"));
    }

    public Flux<MetricDataPoint> streamErrorRate(Duration interval) {
        return Flux.interval(interval)
                .map(t -> new MetricDataPoint("http.error.rate",
                        random.nextDouble() * 5, "%"));
    }
}
