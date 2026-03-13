package com.kafka.masterclass;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Boot Kafka Masterclass
 *
 * Concepts covered:
 *  1.  Topics, Partitions, Replication — {@link com.kafka.masterclass.config.KafkaTopicConfig}
 *  2.  Producer with Acks=all, Idempotence, Transactions — {@link com.kafka.masterclass.producer.OrderProducer}
 *  3.  Consumer Groups, Partition Assignment — {@link com.kafka.masterclass.consumer.OrderConsumer}
 *  4.  Batch Consumer — {@link com.kafka.masterclass.consumer.BatchOrderConsumer}
 *  5.  Manual Offset Commit (MANUAL_IMMEDIATE) — {@link com.kafka.masterclass.consumer.OrderConsumer}
 *  6.  Dead Letter Queue (DLQ) — {@link com.kafka.masterclass.dlq.DlqPublisher}
 *  7.  Retry with Exponential Back-off — {@link com.kafka.masterclass.retry.RetryableConsumer}
 *  8.  Avro + Schema Registry — {@link com.kafka.masterclass.producer.AvroOrderProducer}
 *  9.  Kafka Streams — word count, aggregation, join — {@link com.kafka.masterclass.streams.OrderAggregationStream}
 * 10.  Transactions (exactly-once) — {@link com.kafka.masterclass.producer.TransactionalOrderProducer}
 * 11.  Idempotent Consumer (Redis deduplication) — {@link com.kafka.masterclass.consumer.IdempotentConsumer}
 * 12.  Consumer Rebalance Listener — {@link com.kafka.masterclass.consumer.RebalanceAwareConsumer}
 * 13.  Producer Interceptor — {@link com.kafka.masterclass.interceptor.AuditProducerInterceptor}
 * 14.  Consumer Interceptor — {@link com.kafka.masterclass.interceptor.TracingConsumerInterceptor}
 * 15.  Custom Serde / Serializer — {@link com.kafka.masterclass.serialization.JsonSerde}
 * 16.  Metrics &amp; Micrometer — {@link com.kafka.masterclass.metrics.KafkaMetricsService}
 * 17.  Health Check — {@link com.kafka.masterclass.health.KafkaHealthIndicator}
 * 18.  Scheduled Producer (timed simulation) — {@link com.kafka.masterclass.scheduler.OrderSimulator}
 * 19.  Multi-topic fan-out — {@link com.kafka.masterclass.producer.FanOutProducer}
 * 20.  Compacted topics &amp; Tombstone records — {@link com.kafka.masterclass.producer.CompactedTopicProducer}
 */
@SpringBootApplication
@EnableKafka
@EnableKafkaStreams
@EnableScheduling
public class KafkaMasterclassApplication {
    public static void main(String[] args) {
        SpringApplication.run(KafkaMasterclassApplication.class, args);
    }
}
