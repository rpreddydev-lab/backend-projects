package com.kafka.masterclass.dlq;

import com.kafka.masterclass.model.OrderEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/**
 * DLQ Publisher — Concept: Dead Letter Queue Pattern
 *
 * When a message cannot be processed after N retries, it must not be discarded
 * silently (data loss) or retried forever (stuck consumer). Instead:
 *
 *  1. Publish to orders.dlq topic for inspection and potential replay
 *  2. Persist to database for operations team visibility
 *  3. Emit metrics alert
 *
 * DLQ Best Practices:
 *  - Preserve original headers + add error context headers
 *  - Include original topic/partition/offset in headers for traceability
 *  - Use a separate consumer group on the DLQ for alerting
 *  - Never auto-consume from DLQ — require manual replay after fixing the bug
 *
 * Retry Topic Pattern vs DLQ:
 *  orders.retry — active, consumed automatically, implements back-off
 *  orders.dlq   — passive, consumed only by alert/replay tooling
 */
@Component
public class DlqPublisher {

    private static final Logger log = LoggerFactory.getLogger(DlqPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final DeadLetterRepository          dlqRepository;

    @Value("${app.kafka.topics.orders-dlq}")
    private String ordersDlqTopic;

    @Value("${app.kafka.topics.orders-retry}")
    private String ordersRetryTopic;

    public DlqPublisher(@Qualifier("kafkaTemplate") KafkaTemplate<String, Object> kafkaTemplate,
                        DeadLetterRepository dlqRepository) {
        this.kafkaTemplate = kafkaTemplate;
        this.dlqRepository = dlqRepository;
    }

    /**
     * Publish failed order to the DLQ topic AND persist to database.
     */
    public void publishToDlq(OrderEvent order, String errorMessage) {
        log.warn("[DLQ] Publishing order [{}] to DLQ. Error: {}", order.getOrderId(), errorMessage);

        Message<OrderEvent> dlqMessage = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC,           ordersDlqTopic)
                .setHeader(KafkaHeaders.KEY,             order.getOrderId())
                .setHeader("original-topic",             "orders")
                .setHeader("error-message",              errorMessage)
                .setHeader("retry-count",                String.valueOf(order.getRetryCount()))
                .setHeader("failed-at",                  String.valueOf(System.currentTimeMillis()))
                .setHeader("source-service",             "order-service")
                .build();

        kafkaTemplate.send(dlqMessage).whenComplete((r, ex) -> {
            if (ex != null) {
                log.error("[DLQ] CRITICAL: Could not publish to DLQ for order [{}]: {}",
                        order.getOrderId(), ex.getMessage());
            } else {
                log.warn("[DLQ] Order [{}] published to DLQ at offset {}",
                        order.getOrderId(), r.getRecordMetadata().offset());
            }
        });

        // Persist to database for ops visibility
        try {
            DeadLetterRecord record = DeadLetterRecord.from(order, errorMessage);
            dlqRepository.save(record);
        } catch (Exception e) {
            log.error("[DLQ] Failed to persist DLQ record to DB: {}", e.getMessage());
        }
    }

    /**
     * Publish to retry topic (not DLQ) — message is still being actively retried.
     */
    public void publishToRetry(OrderEvent order) {
        log.info("[RETRY] Re-publishing order [{}] to retry topic (attempt #{})",
                order.getOrderId(), order.getRetryCount());

        Message<OrderEvent> retryMessage = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC,  ordersRetryTopic)
                .setHeader(KafkaHeaders.KEY,    order.getOrderId())
                .setHeader("retry-count",       String.valueOf(order.getRetryCount()))
                .build();

        kafkaTemplate.send(retryMessage).whenComplete((r, ex) -> {
            if (ex != null) {
                log.error("[RETRY] Failed to publish retry for order [{}]: {}",
                        order.getOrderId(), ex.getMessage());
            }
        });
    }
}
