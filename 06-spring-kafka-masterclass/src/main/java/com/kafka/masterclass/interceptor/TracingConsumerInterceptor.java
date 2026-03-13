package com.kafka.masterclass.interceptor;

import org.apache.kafka.clients.consumer.ConsumerInterceptor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracing Consumer Interceptor — Concept: Consumer Interceptor
 *
 * ConsumerInterceptor is called in the consumer's I/O thread AFTER
 * records are fetched but BEFORE they are delivered to the listener.
 *
 * Lifecycle:
 *  onConsume()   — called after poll() returns. Can filter or modify records.
 *                  Returns the (possibly modified) ConsumerRecords.
 *  onCommit()    — called after offset commit. Useful for tracking committed offsets.
 *  close()       — called when consumer is closed.
 *
 * Use cases:
 *  - Extract and propagate tracing context (W3C Trace-Context, B3)
 *  - Consumer-side metrics (received count, lag)
 *  - Record filtering (e.g., discard records older than N hours)
 *  - Payload decryption / header decoding
 *
 * Note: Like ProducerInterceptor, instantiated via reflection — no Spring DI.
 */
public class TracingConsumerInterceptor implements ConsumerInterceptor<String, Object> {

    private static final Logger log = LoggerFactory.getLogger(TracingConsumerInterceptor.class);

    private static final AtomicLong totalReceived = new AtomicLong(0);
    private static final AtomicLong totalCommitted = new AtomicLong(0);

    @Override
    public ConsumerRecords<String, Object> onConsume(ConsumerRecords<String, Object> records) {
        if (records.isEmpty()) return records;

        for (ConsumerRecord<String, Object> record : records) {
            totalReceived.incrementAndGet();

            // Extract distributed tracing headers
            String correlationId = extractHeader(record, "correlation-id");
            String producedAt    = extractHeader(record, "produced-at");
            String sourceApp     = extractHeader(record, "source-app");

            if (correlationId != null) {
                // In production: MDC.put("correlationId", correlationId) for log correlation
                log.trace("[INTERCEPTOR-C] Received topic={} partition={} offset={} " +
                                "correlationId={} sourceApp={} producedAt={}",
                        record.topic(), record.partition(), record.offset(),
                        correlationId, sourceApp, producedAt);
            }

            // Compute consumer lag signal (consumer-side)
            long producedAtMs = producedAt != null ? Long.parseLong(producedAt) : -1;
            if (producedAtMs > 0) {
                long lag = System.currentTimeMillis() - producedAtMs;
                if (lag > 30_000) {
                    log.warn("[INTERCEPTOR-C] High lag detected: {}ms for topic={} partition={}",
                            lag, record.topic(), record.partition());
                }
            }
        }

        return records; // Can return a filtered subset here
    }

    @Override
    public void onCommit(Map<TopicPartition, OffsetAndMetadata> offsets) {
        totalCommitted.addAndGet(offsets.size());
        log.trace("[INTERCEPTOR-C] Committed {} offsets", offsets.size());
    }

    @Override
    public void close() {
        log.info("[INTERCEPTOR-C] Closing — total received={} committed={}",
                totalReceived.get(), totalCommitted.get());
    }

    @Override
    public void configure(Map<String, ?> configs) {
        log.debug("[INTERCEPTOR-C] TracingConsumerInterceptor configured");
    }

    private String extractHeader(ConsumerRecord<?, ?> record, String headerName) {
        Header header = record.headers().lastHeader(headerName);
        return header != null ? new String(header.value(), StandardCharsets.UTF_8) : null;
    }

    public static long getTotalReceived()  { return totalReceived.get(); }
    public static long getTotalCommitted() { return totalCommitted.get(); }
}
