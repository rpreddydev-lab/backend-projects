package com.kafka.masterclass.consumer;

import com.kafka.masterclass.metrics.KafkaMetricsService;
import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import com.kafka.masterclass.service.OrderProcessingService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.TopicPartition;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Order Consumer — Concepts:
 *
 *  1. @KafkaListener
 *     topics         — subscribes to the topic
 *     groupId        — consumer group (overrides app default)
 *     containerFactory — selects which listener container to use
 *     concurrency    — can also be set per-listener
 *
 *  2. Manual Offset Acknowledgment
 *     AckMode.MANUAL_IMMEDIATE + Acknowledgment.acknowledge() means
 *     the offset is committed only AFTER the business logic succeeds.
 *     If the app crashes before ack, the message is redelivered.
 *     This guarantees AT-LEAST-ONCE delivery semantics.
 *
 *  3. @Header injection
 *     Spring extracts Kafka metadata headers (partition, offset, key, topic)
 *     and injects them as method parameters.
 *
 *  4. ConsumerRecord<K,V> parameter
 *     Direct access to the full Kafka record including all headers.
 *
 *  5. Partition-specific listener
 *     @TopicPartition allows subscribing to specific partitions — useful
 *     for ordered processing guarantees on a subset of data.
 */
@Component
public class OrderConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderConsumer.class);

    private final OrderProcessingService orderProcessingService;
    private final KafkaMetricsService    metricsService;

    public OrderConsumer(OrderProcessingService orderProcessingService,
                         KafkaMetricsService metricsService) {
        this.orderProcessingService = orderProcessingService;
        this.metricsService         = metricsService;
    }

    // ── Main listener ─────────────────────────────────────────────────────────

    @KafkaListener(
            topics           = "${app.kafka.topics.orders}",
            groupId          = "order-processor-group",
            containerFactory = "orderListenerContainerFactory"
    )
    public void consume(
            @Payload OrderEvent order,
            @Header(KafkaHeaders.RECEIVED_TOPIC)       String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION)   int partition,
            @Header(KafkaHeaders.OFFSET)               long offset,
            @Header(KafkaHeaders.RECEIVED_KEY)         String key,
            Acknowledgment acknowledgment) {

        long start = System.currentTimeMillis();
        log.info("[CONSUMER] Received order [{}] from topic={} partition={} offset={}",
                order.getOrderId(), topic, partition, offset);

        try {
            // Business logic
            orderProcessingService.process(order);

            // Commit the offset ONLY after successful processing
            acknowledgment.acknowledge();

            metricsService.recordConsumed(topic, partition);
            metricsService.recordLatency(topic, System.currentTimeMillis() - start);

            log.info("[CONSUMER] Order [{}] processed and offset committed", order.getOrderId());

        } catch (Exception e) {
            // Do NOT acknowledge — the ErrorHandler will retry then DLQ
            log.error("[CONSUMER] Processing failed for order [{}] at offset {}: {}",
                    order.getOrderId(), offset, e.getMessage());
            throw e; // rethrow so DefaultErrorHandler kicks in
        }
    }

    // ── Full ConsumerRecord access ────────────────────────────────────────────

    @KafkaListener(
            topics           = "${app.kafka.topics.orders}",
            groupId          = "order-audit-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeForAudit(ConsumerRecord<String, Object> record,
                                Acknowledgment acknowledgment) {
        // Extract custom headers set by AuditProducerInterceptor
        byte[] correlationIdBytes = record.headers().lastHeader("correlation-id") != null
                ? record.headers().lastHeader("correlation-id").value() : null;
        String correlationId = correlationIdBytes != null
                ? new String(correlationIdBytes) : "unknown";

        log.debug("[AUDIT] Order key={} correlationId={} partition={} offset={}",
                record.key(), correlationId, record.partition(), record.offset());
        acknowledgment.acknowledge();
    }

    // ── Partition-specific listener ───────────────────────────────────────────

    /**
     * Demonstrates subscribing to specific partitions.
     * This consumer ONLY processes messages from partition 0.
     * Use case: priority queue — high-priority orders on partition 0.
     */
    @KafkaListener(
            topicPartitions = @TopicPartition(
                    topic         = "${app.kafka.topics.orders}",
                    partitions    = {"0"}
            ),
            groupId          = "order-priority-group",
            containerFactory = "orderListenerContainerFactory"
    )
    public void consumePriorityPartition(
            @Payload OrderEvent order,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment) {
        log.info("[PRIORITY] Processing high-priority order [{}] from partition 0 offset {}",
                order.getOrderId(), offset);
        acknowledgment.acknowledge();
    }
}
