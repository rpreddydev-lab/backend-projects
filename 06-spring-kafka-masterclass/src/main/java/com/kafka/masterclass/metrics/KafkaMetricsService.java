package com.kafka.masterclass.metrics;

import com.kafka.masterclass.interceptor.AuditProducerInterceptor;
import com.kafka.masterclass.interceptor.TracingConsumerInterceptor;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Kafka Metrics Service — Concept: Observability
 *
 * Production Kafka monitoring must cover:
 *
 *  Producer metrics:
 *   - record-send-rate     — messages/sec
 *   - record-error-rate    — failed sends/sec
 *   - request-latency-avg  — avg broker RTT
 *   - batch-size-avg       — average batch utilization
 *
 *  Consumer metrics:
 *   - records-consumed-rate  — messages processed/sec
 *   - fetch-latency-avg      — broker fetch time
 *   - records-lag            — consumer lag per partition (CRITICAL)
 *   - records-lag-max        — max lag across all partitions
 *
 *  Kafka Streams metrics:
 *   - process-rate           — records processed/sec per task
 *   - commit-rate            — state store commits/sec
 *   - restore-consumer-rate  — state restoration speed on startup
 *
 * Spring Kafka auto-publishes many of these to Micrometer when
 * listener.observation-enabled=true is set (Spring Kafka 3.x).
 *
 * This class adds APPLICATION-LEVEL metrics on top.
 */
@Service
public class KafkaMetricsService {

    private final MeterRegistry meterRegistry;

    private final ConcurrentHashMap<String, Counter>  consumedCounters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Counter>  producedCounters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Timer>    latencyTimers    = new ConcurrentHashMap<>();

    public KafkaMetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @PostConstruct
    public void registerInterceptorGauges() {
        // Expose interceptor counters as Micrometer gauges
        Gauge.builder("kafka.producer.interceptor.sent",
                        AuditProducerInterceptor::getTotalSent)
                .description("Total records sent (producer interceptor)")
                .register(meterRegistry);

        Gauge.builder("kafka.producer.interceptor.acked",
                        AuditProducerInterceptor::getTotalAcked)
                .description("Total records acknowledged (producer interceptor)")
                .register(meterRegistry);

        Gauge.builder("kafka.producer.interceptor.errors",
                        AuditProducerInterceptor::getTotalErrors)
                .description("Total send errors (producer interceptor)")
                .register(meterRegistry);

        Gauge.builder("kafka.consumer.interceptor.received",
                        TracingConsumerInterceptor::getTotalReceived)
                .description("Total records received (consumer interceptor)")
                .register(meterRegistry);
    }

    // ── Application-level consumed counter ───────────────────────────────────

    public void recordConsumed(String topic, int partition) {
        String key = topic + "-" + partition;
        consumedCounters.computeIfAbsent(key, k ->
                Counter.builder("kafka.consumer.records.consumed")
                        .tag("topic",     topic)
                        .tag("partition", String.valueOf(partition))
                        .description("Number of records consumed per topic/partition")
                        .register(meterRegistry)
        ).increment();
    }

    // ── Application-level produced counter ────────────────────────────────────

    public void recordProduced(String topic) {
        producedCounters.computeIfAbsent(topic, k ->
                Counter.builder("kafka.producer.records.produced")
                        .tag("topic", topic)
                        .description("Number of records produced per topic")
                        .register(meterRegistry)
        ).increment();
    }

    // ── Processing latency timer ──────────────────────────────────────────────

    public void recordLatency(String topic, long durationMs) {
        latencyTimers.computeIfAbsent(topic, k ->
                Timer.builder("kafka.consumer.processing.duration")
                        .tag("topic", topic)
                        .description("Consumer message processing duration")
                        .publishPercentiles(0.5, 0.95, 0.99)
                        .register(meterRegistry)
        ).record(durationMs, TimeUnit.MILLISECONDS);
    }

    // ── DLQ counter ───────────────────────────────────────────────────────────

    public void recordDlq(String topic, String reason) {
        Counter.builder("kafka.consumer.dlq.published")
                .tag("topic",  topic)
                .tag("reason", reason)
                .description("Messages routed to DLQ")
                .register(meterRegistry)
                .increment();
    }
}
