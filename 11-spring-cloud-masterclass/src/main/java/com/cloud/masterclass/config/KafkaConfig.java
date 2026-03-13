package com.cloud.masterclass.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

import com.cloud.masterclass.event.OrderEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Kafka Configuration (maps to AWS MSK in production).
 *
 * <p>Key concepts demonstrated:
 * <ul>
 *   <li>Producer with JSON serialisation</li>
 *   <li>Consumer with JSON deserialisation + trusted packages</li>
 *   <li>Manual acknowledgement mode (MANUAL_IMMEDIATE)</li>
 *   <li>Dead Letter Topic (DLT) — failed messages go to {@code orders.DLT}</li>
 *   <li>Retry with backoff — 3 retries, 2 second intervals</li>
 *   <li>Topic creation with replication factor 3 (production MSK uses 3 brokers)</li>
 *   <li>Idempotent producer — prevents duplicate messages</li>
 * </ul>
 *
 * <p><strong>AWS MSK notes:</strong>
 * <ul>
 *   <li>Use {@code SASL_SSL} with IAM auth on MSK</li>
 *   <li>Bootstrap servers come from MSK's "Get bootstrap servers" button</li>
 *   <li>Topics are auto-created only if MSK has {@code auto.create.topics.enable=true}</li>
 *   <li>Prefer Terraform to pre-create topics with correct replication factor</li>
 * </ul>
 */
@Configuration
public class KafkaConfig {

    // ---------------------------------------------------------------
    // Topic names — centralised constants
    // ---------------------------------------------------------------
    public static final String ORDERS_TOPIC      = "orders";
    public static final String ORDERS_DLT        = "orders.DLT";
    public static final String NOTIFICATIONS_TOPIC = "notifications";

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id:cloud-masterclass-group}")
    private String groupId;

    // ---------------------------------------------------------------
    // Topic beans — Spring auto-creates these on startup
    // ---------------------------------------------------------------

    /**
     * Main orders topic.
     * 3 partitions = 3 parallel consumers; replication factor 1 for local dev
     * (use 3 in production with MSK multi-AZ).
     */
    @Bean
    public NewTopic ordersTopic() {
        return TopicBuilder.name(ORDERS_TOPIC)
                .partitions(3)
                .replicas(1)                          // set to 3 for MSK
                .config("retention.ms", "604800000")  // 7 days
                .config("min.insync.replicas", "1")   // set to 2 for MSK
                .build();
    }

    /** Dead Letter Topic — receives messages that failed after all retries */
    @Bean
    public NewTopic ordersDlt() {
        return TopicBuilder.name(ORDERS_DLT)
                .partitions(3)
                .replicas(1)
                .config("retention.ms", "2592000000") // 30 days — keep failures longer
                .build();
    }

    @Bean
    public NewTopic notificationsTopic() {
        return TopicBuilder.name(NOTIFICATIONS_TOPIC)
                .partitions(2)
                .replicas(1)
                .build();
    }

    // ---------------------------------------------------------------
    // Producer
    // ---------------------------------------------------------------

    @Bean
    public ProducerFactory<String, OrderEvent> producerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        // Idempotent producer: enables exactly-once delivery within a single session
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        // Wait for all in-sync replicas to acknowledge
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        // Retry up to 3 times before declaring a send failure
        props.put(ProducerConfig.RETRIES_CONFIG, 3);
        // Batch size (16KB) and linger: trade small latency for better throughput
        props.put(ProducerConfig.BATCH_SIZE_CONFIG, 16384);
        props.put(ProducerConfig.LINGER_MS_CONFIG, 5);
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    public KafkaTemplate<String, OrderEvent> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    // ---------------------------------------------------------------
    // Consumer
    // ---------------------------------------------------------------

    @Bean
    public ConsumerFactory<String, OrderEvent> consumerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, JsonDeserializer.class);
        // Trust the OrderEvent class for deserialization
        props.put(JsonDeserializer.TRUSTED_PACKAGES, "com.cloud.masterclass.event");
        props.put(JsonDeserializer.VALUE_DEFAULT_TYPE, OrderEvent.class.getName());
        // Manual offset commit — we ack only after successful processing
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        // Start from beginning if no committed offset (dev mode)
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        // Max 10 records per poll to control memory usage
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 10);
        return new DefaultKafkaConsumerFactory<>(props);
    }

    /**
     * Listener container factory with:
     * - Manual acknowledgement (MANUAL_IMMEDIATE)
     * - Dead Letter Topic error handler with FixedBackOff (3 retries, 2s interval)
     */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, OrderEvent> kafkaListenerContainerFactory(
            ConsumerFactory<String, OrderEvent> consumerFactory,
            KafkaTemplate<String, OrderEvent> kafkaTemplate) {

        ConcurrentKafkaListenerContainerFactory<String, OrderEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);

        // Manual acknowledgement — consumer calls Acknowledgment.acknowledge() on success
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);

        // Error handler: retry 3 times every 2 seconds, then send to DLT
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate);
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                recoverer,
                new FixedBackOff(2000L, 3L)  // 2s interval, 3 retries
        );
        factory.setCommonErrorHandler(errorHandler);

        // Concurrency: 3 threads = one per partition of the orders topic
        factory.setConcurrency(3);

        return factory;
    }
}
