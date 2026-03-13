package com.kafka.masterclass.interceptor;

import org.apache.kafka.clients.producer.ProducerInterceptor;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.header.Headers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Audit Producer Interceptor — Concept: Producer Interceptor
 *
 * ProducerInterceptor is called in the producer's I/O thread BEFORE
 * the record is serialized and sent to the broker.
 *
 * Lifecycle:
 *  onSend()        — called for every ProducerRecord before it is batched.
 *                    Can modify the record (add headers, transform payload).
 *                    IMPORTANT: must not throw exceptions — log and return.
 *  onAcknowledgement() — called after the broker ACKs (or after error).
 *                    Use for metrics, logging, circuit-breaker signalling.
 *  close()         — called when the producer is closed. Release resources.
 *
 * Use cases:
 *  - Add distributed tracing headers (correlation-id, span-id)
 *  - Timestamp injection (producer-side created-at)
 *  - Record-level metrics (total sent, per-topic counts)
 *  - Schema version tagging
 *  - Payload size enforcement
 *
 * Note: Interceptor classes are instantiated by Kafka directly via reflection —
 * Spring DI is NOT available here. Use static counters or ThreadLocals.
 */
public class AuditProducerInterceptor implements ProducerInterceptor<String, Object> {

    private static final Logger log = LoggerFactory.getLogger(AuditProducerInterceptor.class);

    // In-interceptor metrics (no Spring DI available — use static atomics)
    private static final AtomicLong totalSent  = new AtomicLong(0);
    private static final AtomicLong totalAcked = new AtomicLong(0);
    private static final AtomicLong totalErrors= new AtomicLong(0);

    @Override
    public ProducerRecord<String, Object> onSend(ProducerRecord<String, Object> record) {
        Headers headers = record.headers();

        // Add correlation-id if not already present
        if (headers.lastHeader("correlation-id") == null) {
            headers.add("correlation-id",
                    UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8));
        }

        // Add producer timestamp
        headers.add("produced-at",
                String.valueOf(System.currentTimeMillis()).getBytes(StandardCharsets.UTF_8));

        // Add source service identifier
        headers.add("source-app",
                "spring-kafka-masterclass".getBytes(StandardCharsets.UTF_8));

        // Payload size check — warn if > 1MB
        if (record.value() != null) {
            String valueStr = record.value().toString();
            if (valueStr.length() > 1_000_000) {
                log.warn("[INTERCEPTOR] Large payload ({} bytes) for topic={}",
                        valueStr.length(), record.topic());
            }
        }

        totalSent.incrementAndGet();
        log.trace("[INTERCEPTOR] onSend: topic={} key={} partition={}",
                record.topic(), record.key(), record.partition());

        return record; // return (possibly modified) record
    }

    @Override
    public void onAcknowledgement(RecordMetadata metadata, Exception exception) {
        if (exception != null) {
            totalErrors.incrementAndGet();
            log.warn("[INTERCEPTOR] Send error for topic={}: {}",
                    metadata != null ? metadata.topic() : "unknown", exception.getMessage());
        } else {
            totalAcked.incrementAndGet();
            log.trace("[INTERCEPTOR] ACK: topic={} partition={} offset={}",
                    metadata.topic(), metadata.partition(), metadata.offset());
        }
    }

    @Override
    public void close() {
        log.info("[INTERCEPTOR] Closing — total sent={} acked={} errors={}",
                totalSent.get(), totalAcked.get(), totalErrors.get());
    }

    @Override
    public void configure(Map<String, ?> configs) {
        // Access producer configs if needed (e.g., bootstrap.servers)
        log.debug("[INTERCEPTOR] AuditProducerInterceptor configured");
    }

    // Static accessors for metrics endpoint
    public static long getTotalSent()   { return totalSent.get(); }
    public static long getTotalAcked()  { return totalAcked.get(); }
    public static long getTotalErrors() { return totalErrors.get(); }
}
