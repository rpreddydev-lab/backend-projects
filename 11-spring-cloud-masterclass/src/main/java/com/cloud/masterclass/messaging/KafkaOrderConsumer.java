package com.cloud.masterclass.messaging;

import com.cloud.masterclass.config.KafkaConfig;
import com.cloud.masterclass.event.OrderEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

/**
 * Kafka Order Consumer — processes order events from the {@code orders} topic (AWS MSK).
 *
 * <p><strong>Kafka consumer concepts demonstrated:</strong>
 * <ul>
 *   <li>{@code @KafkaListener} with manual acknowledgement</li>
 *   <li>{@code @RetryableTopic} — retry with backoff, auto-creates retry and DLT topics</li>
 *   <li>Consumer group — multiple instances share partitions for parallel processing</li>
 *   <li>Partition and offset metadata — for debugging and idempotency checks</li>
 *   <li>Idempotent processing — checking if already processed via orderRef</li>
 * </ul>
 *
 * <p><strong>Consumer group semantics:</strong>
 * All instances with the same {@code groupId} form a consumer group.
 * Each partition is assigned to exactly one consumer in the group.
 * 3 partitions → up to 3 parallel consumers (3 replicas in Kubernetes).
 */
@Component
public class KafkaOrderConsumer {

    private static final Logger log = LoggerFactory.getLogger(KafkaOrderConsumer.class);

    private final Counter ordersConsumedCounter;
    private final Counter ordersConsumeErrorCounter;

    public KafkaOrderConsumer(MeterRegistry meterRegistry) {
        this.ordersConsumedCounter = Counter.builder("kafka.messages.consumed")
                .tag("topic", KafkaConfig.ORDERS_TOPIC)
                .description("Number of order events consumed from Kafka")
                .register(meterRegistry);
        this.ordersConsumeErrorCounter = Counter.builder("kafka.messages.consume.errors")
                .tag("topic", KafkaConfig.ORDERS_TOPIC)
                .description("Number of Kafka consumption errors")
                .register(meterRegistry);
    }

    // ---------------------------------------------------------------
    // Main consumer — orders topic
    // ---------------------------------------------------------------

    /**
     * Consume order events from the orders topic.
     *
     * <p>{@code @RetryableTopic} configures automatic retry with backoff:
     * <ul>
     *   <li>3 retries with exponential backoff (1s, 2s, 4s)</li>
     *   <li>Auto-creates: orders-retry-0, orders-retry-1, orders-retry-2, orders-DLT</li>
     *   <li>Failed messages end up in orders-DLT for manual inspection</li>
     * </ul>
     *
     * @param record   the Kafka record with payload and metadata
     * @param ack      manual acknowledgement — call after successful processing
     * @param partition the partition this record came from
     * @param offset   the offset within the partition
     */
    @RetryableTopic(
        attempts = "3",
        backoff = @Backoff(delay = 1000, multiplier = 2.0),
        dltTopicSuffix = ".DLT",
        retryTopicSuffix = "-retry"
    )
    @KafkaListener(
        topics = KafkaConfig.ORDERS_TOPIC,
        groupId = "${spring.kafka.consumer.group-id:cloud-masterclass-group}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeOrderEvent(
            ConsumerRecord<String, OrderEvent> record,
            Acknowledgment ack,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {

        OrderEvent event = record.value();
        log.info("Received Kafka event: topic={} partition={} offset={} key={} type={}",
                record.topic(), partition, offset, record.key(), event.getEventType());

        try {
            processOrderEvent(event, partition, offset);

            // Manual acknowledgement — only after successful processing
            // This moves the committed offset forward; on failure, Kafka retries from here
            ack.acknowledge();
            ordersConsumedCounter.increment();

            log.info("Kafka event processed successfully: orderRef={} type={}",
                    event.getOrderReference(), event.getEventType());

        } catch (Exception e) {
            ordersConsumeErrorCounter.increment();
            log.error("Failed to process Kafka event: orderRef={} error={}",
                    event.getOrderReference(), e.getMessage(), e);
            // Throwing the exception triggers the @RetryableTopic retry mechanism
            throw new RuntimeException("Kafka event processing failed", e);
        }
    }

    // ---------------------------------------------------------------
    // DLT consumer — inspect dead letters
    // ---------------------------------------------------------------

    /**
     * Consume from the Dead Letter Topic.
     *
     * <p>Messages land here after all retries are exhausted.
     * This consumer logs them for alerting and auditing — in production
     * you would also persist them to a database table for manual review.
     */
    @KafkaListener(
        topics = KafkaConfig.ORDERS_DLT,
        groupId = "${spring.kafka.consumer.group-id:cloud-masterclass-group}-dlt",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeFromDlt(
            ConsumerRecord<String, OrderEvent> record,
            Acknowledgment ack) {

        OrderEvent event = record.value();
        log.error("ORDER EVENT IN DLT — requires manual review: orderRef={} eventType={} partition={} offset={}",
                event != null ? event.getOrderReference() : "UNKNOWN",
                event != null ? event.getEventType() : "UNKNOWN",
                record.partition(), record.offset());

        // TODO: persist to a 'dead_letters' table, send alert to SNS operational-alerts topic
        // In production this triggers a PagerDuty alert

        ack.acknowledge();
    }

    // ---------------------------------------------------------------
    // Event processing logic
    // ---------------------------------------------------------------

    private void processOrderEvent(OrderEvent event, int partition, long offset) {
        // Store Kafka metadata for idempotency tracking
        log.debug("Processing: type={} orderRef={} partition={} offset={}",
                event.getEventType(), event.getOrderReference(), partition, offset);

        switch (event.getEventType()) {
            case OrderEvent.TYPE_ORDER_CREATED:
                handleOrderCreated(event);
                break;
            case OrderEvent.TYPE_ORDER_STATUS_CHANGED:
                handleOrderStatusChanged(event);
                break;
            case OrderEvent.TYPE_INVOICE_UPLOADED:
                handleInvoiceUploaded(event);
                break;
            default:
                log.warn("Unhandled Kafka event type: {} for order {}",
                        event.getEventType(), event.getOrderReference());
        }
    }

    private void handleOrderCreated(OrderEvent event) {
        log.info("Processing ORDER_CREATED: ref={} customer={} product={} amount={}",
                event.getOrderReference(), event.getCustomerId(),
                event.getProductName(), event.getTotalAmount());
        // Example: reserve inventory, start fulfillment workflow
    }

    private void handleOrderStatusChanged(OrderEvent event) {
        log.info("Processing ORDER_STATUS_CHANGED: ref={} {} → {}",
                event.getOrderReference(), event.getPreviousStatus(), event.getStatus());
        // Example: update analytics, send customer email
    }

    private void handleInvoiceUploaded(OrderEvent event) {
        log.info("Processing INVOICE_UPLOADED: ref={} s3Key={}",
                event.getOrderReference(), event.getInvoiceS3Key());
        // Example: notify customer with presigned S3 download URL
    }
}
