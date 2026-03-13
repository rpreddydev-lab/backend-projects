package com.kafka.masterclass.config;

import com.kafka.masterclass.interceptor.AuditProducerInterceptor;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.kafka.transaction.KafkaTransactionManager;

import java.util.HashMap;
import java.util.Map;

/**
 * Producer Configuration — Concepts demonstrated:
 *
 *  1. Idempotent Producer
 *     enable.idempotence=true ensures exactly-once delivery per producer session.
 *     The broker assigns a Producer ID (PID) and a sequence number to each message.
 *     Duplicates caused by retries are detected and discarded by the broker.
 *
 *  2. acks=all (acks=-1)
 *     The producer waits until ALL in-sync replicas (ISR) acknowledge the write.
 *     Combined with min.insync.replicas=2 this guarantees no data loss even if
 *     the leader broker crashes immediately after the write.
 *
 *  3. Transactional Producer
 *     transactional.id is set so the producer can use begin/commit/abort semantics.
 *     Consumers with isolation.level=read_committed only see committed messages.
 *     This enables Exactly-Once Semantics (EOS) across multiple topics.
 *
 *  4. Compression (snappy)
 *     Reduces network bandwidth and storage. Snappy is CPU-efficient.
 *     Other options: gzip (higher compression), lz4 (fastest), zstd (best ratio).
 *
 *  5. Batching (batch.size + linger.ms)
 *     batch.size=16384 — accumulate up to 16KB before sending.
 *     linger.ms=5 — wait up to 5ms for more messages to batch.
 *     Higher throughput at the cost of a tiny latency increase.
 *
 *  6. Producer Interceptor
 *     AuditProducerInterceptor adds correlation headers and timestamps to every
 *     record before it hits the wire. Transparent to application code.
 */
@Configuration
public class KafkaProducerConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    // ── Base producer properties ─────────────────────────────────────────────

    private Map<String, Object> baseProducerProps() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,               bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,            StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,          JsonSerializer.class);

        // Reliability
        props.put(ProducerConfig.ACKS_CONFIG,                            "all");
        props.put(ProducerConfig.RETRIES_CONFIG,                         3);
        props.put(ProducerConfig.RETRY_BACKOFF_MS_CONFIG,                1000);
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG,              30_000);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG,             120_000);

        // Idempotence — requires acks=all, retries>0, max.in.flight.per.connection<=5
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG,              true);
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION,  5);

        // Throughput optimisation
        props.put(ProducerConfig.BATCH_SIZE_CONFIG,                      16_384);
        props.put(ProducerConfig.LINGER_MS_CONFIG,                       5);
        props.put(ProducerConfig.BUFFER_MEMORY_CONFIG,                   33_554_432L);
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG,                "snappy");

        // Interceptor — adds audit headers transparently
        props.put(ProducerConfig.INTERCEPTOR_CLASSES_CONFIG,
                AuditProducerInterceptor.class.getName());

        // Type information in headers (enables polymorphic deserialization)
        props.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, true);

        return props;
    }

    // ── Non-transactional factory ────────────────────────────────────────────

    @Bean("producerFactory")
    public ProducerFactory<String, Object> producerFactory() {
        return new DefaultKafkaProducerFactory<>(baseProducerProps());
    }

    @Bean("kafkaTemplate")
    public KafkaTemplate<String, Object> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    // ── Transactional factory ────────────────────────────────────────────────

    @Bean("transactionalProducerFactory")
    public ProducerFactory<String, Object> transactionalProducerFactory() {
        Map<String, Object> props = new HashMap<>(baseProducerProps());
        // Each producer instance gets a unique suffix appended to transactional.id
        props.put(ProducerConfig.TRANSACTIONAL_ID_CONFIG, "masterclass-tx-");
        DefaultKafkaProducerFactory<String, Object> factory =
                new DefaultKafkaProducerFactory<>(props);
        factory.setTransactionIdPrefix("masterclass-tx-");
        return factory;
    }

    @Bean("transactionalKafkaTemplate")
    public KafkaTemplate<String, Object> transactionalKafkaTemplate() {
        return new KafkaTemplate<>(transactionalProducerFactory());
    }

    /**
     * KafkaTransactionManager — integrates Kafka transactions with Spring's
     * @Transactional. Allows a single @Transactional method to atomically
     * publish to multiple topics; if any step throws, all sends are aborted.
     */
    @Bean
    public KafkaTransactionManager<String, Object> kafkaTransactionManager() {
        return new KafkaTransactionManager<>(transactionalProducerFactory());
    }
}
