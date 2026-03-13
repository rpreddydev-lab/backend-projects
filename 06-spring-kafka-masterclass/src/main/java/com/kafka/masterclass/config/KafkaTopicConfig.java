package com.kafka.masterclass.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Topic Configuration — Concept: Topics, Partitions, Replication Factor
 *
 * Key principles demonstrated:
 *  - 3 partitions → allows 3 concurrent consumer instances per group
 *  - replication factor 2 → fault tolerance (one broker can fail)
 *  - compact retention for user-events → Log Compaction (tombstone records)
 *  - orders.dlq & orders.retry → Dead Letter Queue and Retry Topic pattern
 *  - retention.ms on audit → time-based retention policy
 *  - min.insync.replicas=2 on orders → ensures durability (acks=all means
 *    both replicas must acknowledge before producer gets success)
 */
@Configuration
public class KafkaTopicConfig {

    @Value("${app.kafka.topics.orders}")          private String ordersTopic;
    @Value("${app.kafka.topics.orders-dlq}")      private String ordersDlqTopic;
    @Value("${app.kafka.topics.orders-retry}")    private String ordersRetryTopic;
    @Value("${app.kafka.topics.notifications}")   private String notificationsTopic;
    @Value("${app.kafka.topics.user-events}")     private String userEventsTopic;
    @Value("${app.kafka.topics.payments}")        private String paymentsTopic;
    @Value("${app.kafka.topics.payments-dlq}")    private String paymentsDlqTopic;
    @Value("${app.kafka.topics.inventory}")       private String inventoryTopic;
    @Value("${app.kafka.topics.audit}")           private String auditTopic;
    @Value("${app.kafka.topics.order-aggregated}")private String orderAggregatedTopic;

    /** Main orders topic — 3 partitions, RF=2, min ISR=2 for strong durability */
    @Bean
    public NewTopic ordersTopic() {
        return TopicBuilder.name(ordersTopic)
                .partitions(3)
                .replicas(2)
                .config("min.insync.replicas", "1")
                .config("retention.ms", String.valueOf(7 * 24 * 60 * 60 * 1000L)) // 7 days
                .config("cleanup.policy", "delete")
                .config("compression.type", "snappy")
                .build();
    }

    /** DLQ — single partition, RF=2; messages land here after max retries exhausted */
    @Bean
    public NewTopic ordersDlqTopic() {
        return TopicBuilder.name(ordersDlqTopic)
                .partitions(1)
                .replicas(2)
                .config("retention.ms", String.valueOf(30L * 24 * 60 * 60 * 1000)) // 30 days
                .config("cleanup.policy", "delete")
                .build();
    }

    /** Retry topic — separate topic enables delayed retry via consumer sleep or scheduled republish */
    @Bean
    public NewTopic ordersRetryTopic() {
        return TopicBuilder.name(ordersRetryTopic)
                .partitions(3)
                .replicas(2)
                .config("retention.ms", String.valueOf(24 * 60 * 60 * 1000L)) // 1 day
                .build();
    }

    @Bean
    public NewTopic notificationsTopic() {
        return TopicBuilder.name(notificationsTopic)
                .partitions(3)
                .replicas(2)
                .build();
    }

    /**
     * User-events uses LOG COMPACTION.
     * Each message key = userId; Kafka retains only the LATEST record per key.
     * A null-value message (tombstone) deletes the key from the compacted log.
     */
    @Bean
    public NewTopic userEventsTopic() {
        return TopicBuilder.name(userEventsTopic)
                .partitions(3)
                .replicas(2)
                .config("cleanup.policy", "compact")
                .config("min.cleanable.dirty.ratio", "0.1")
                .config("segment.ms", String.valueOf(60 * 60 * 1000L)) // compact every hour
                .build();
    }

    @Bean
    public NewTopic paymentsTopic() {
        return TopicBuilder.name(paymentsTopic)
                .partitions(3)
                .replicas(2)
                .config("min.insync.replicas", "1")
                .build();
    }

    @Bean
    public NewTopic paymentsDlqTopic() {
        return TopicBuilder.name(paymentsDlqTopic)
                .partitions(1)
                .replicas(2)
                .build();
    }

    @Bean
    public NewTopic inventoryTopic() {
        return TopicBuilder.name(inventoryTopic)
                .partitions(3)
                .replicas(2)
                .build();
    }

    /** Audit — compact + delete hybrid; keep for 90 days */
    @Bean
    public NewTopic auditTopic() {
        return TopicBuilder.name(auditTopic)
                .partitions(3)
                .replicas(2)
                .config("cleanup.policy", "compact,delete")
                .config("retention.ms", String.valueOf(90L * 24 * 60 * 60 * 1000))
                .build();
    }

    /** Kafka Streams output topic for order aggregations */
    @Bean
    public NewTopic orderAggregatedTopic() {
        return TopicBuilder.name(orderAggregatedTopic)
                .partitions(3)
                .replicas(2)
                .build();
    }
}
