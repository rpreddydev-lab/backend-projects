package com.kafka.masterclass.producer;

import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.SendResult;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Core Order Producer — Concepts:
 *
 *  1. Sync vs Async send
 *     sendAsync() — fire-and-forget with callback. Highest throughput.
 *     sendSync()  — blocks until broker ACK. Use when caller needs confirmation.
 *
 *  2. Message Key
 *     Kafka routes messages with the same key to the SAME partition (murmur2 hash).
 *     Using orderId as key ensures all events for one order are ordered within
 *     a partition. Using customerId groups all orders per customer on one partition.
 *
 *  3. Headers
 *     Arbitrary metadata (correlation-id, source-service, event-type) attached
 *     without polluting the message payload. Consumed by interceptors/tracers.
 *
 *  4. KafkaTemplate.send() returns CompletableFuture<SendResult>
 *     SendResult contains RecordMetadata: topic, partition, offset, timestamp.
 *
 *  5. Idempotent producer (configured in KafkaProducerConfig)
 *     enable.idempotence=true means retrying a failed send does not produce
 *     duplicate records. The broker deduplicates using (ProducerID, SequenceNum).
 */
@Component
public class OrderProducer {

    private static final Logger log = LoggerFactory.getLogger(OrderProducer.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.orders}")
    private String ordersTopic;

    public OrderProducer(@Qualifier("kafkaTemplate") KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    // ── Async send (preferred for high throughput) ────────────────────────────

    public CompletableFuture<SendResult<String, Object>> sendOrderAsync(OrderEvent order) {
        // Key = orderId → all events for one order land on the same partition
        Message<OrderEvent> message = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC, ordersTopic)
                .setHeader(KafkaHeaders.KEY, order.getOrderId())
                .setHeader("event-type",    "ORDER_CREATED")
                .setHeader("source-service","order-service")
                .setHeader("correlation-id", order.getCorrelationId() != null
                        ? order.getCorrelationId() : UUID.randomUUID().toString())
                .build();

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(message);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to send order [{}]: {}", order.getOrderId(), ex.getMessage());
            } else {
                log.info("Order [{}] sent → topic={} partition={} offset={}",
                        order.getOrderId(),
                        result.getRecordMetadata().topic(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });

        return future;
    }

    // ── Sync send (blocking — use when confirmation is required) ─────────────

    public SendResult<String, Object> sendOrderSync(OrderEvent order) {
        try {
            SendResult<String, Object> result = kafkaTemplate
                    .send(ordersTopic, order.getOrderId(), order)
                    .get(); // blocks here
            log.info("Order [{}] confirmed at offset {}", order.getOrderId(),
                    result.getRecordMetadata().offset());
            return result;
        } catch (Exception e) {
            log.error("Sync send failed for order [{}]: {}", order.getOrderId(), e.getMessage());
            throw new RuntimeException("Failed to send order to Kafka", e);
        }
    }

    // ── Status update send ────────────────────────────────────────────────────

    public void sendStatusUpdate(String orderId, OrderStatus newStatus, String correlationId) {
        OrderEvent update = OrderEvent.builder()
                .orderId(orderId)
                .status(newStatus)
                .correlationId(correlationId)
                .build();

        Message<OrderEvent> message = MessageBuilder
                .withPayload(update)
                .setHeader(KafkaHeaders.TOPIC,  ordersTopic)
                .setHeader(KafkaHeaders.KEY,    orderId)
                .setHeader("event-type",        "ORDER_STATUS_UPDATED")
                .setHeader("correlation-id",    correlationId)
                .build();

        kafkaTemplate.send(message).whenComplete((r, ex) -> {
            if (ex != null) {
                log.error("Status update failed for order [{}]: {}", orderId, ex.getMessage());
            } else {
                log.debug("Status update [{}→{}] sent", orderId, newStatus);
            }
        });
    }

    // ── Send to specific partition (demonstrate partition targeting) ──────────

    public void sendToPartition(OrderEvent order, int partition) {
        kafkaTemplate.send(ordersTopic, partition, order.getOrderId(), order)
                .whenComplete((r, ex) -> {
                    if (ex == null) {
                        log.info("Forced to partition {}: offset={}", partition,
                                r.getRecordMetadata().offset());
                    }
                });
    }
}
