package com.cloud.masterclass.messaging;

import com.cloud.masterclass.config.KafkaConfig;
import com.cloud.masterclass.event.OrderEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Kafka Order Producer — publishes order events to the {@code orders} topic (AWS MSK).
 *
 * <p><strong>Kafka production patterns demonstrated:</strong>
 * <ul>
 *   <li>Async send with CompletableFuture — non-blocking, handles success/failure callbacks</li>
 *   <li>Partition key — using orderReference ensures all events for the same order
 *       land on the same partition (maintaining order within a partition)</li>
 *   <li>Synchronous send option — for critical path where you need confirmation</li>
 *   <li>Error handling and retry semantics</li>
 *   <li>Micrometer metrics — track sent/failed counts</li>
 * </ul>
 *
 * <p><strong>Kafka key design:</strong>
 * The message key determines which partition the message goes to.
 * Using {@code orderReference} as key guarantees:
 * <ul>
 *   <li>All events for the same order are in the same partition</li>
 *   <li>Consumers process events for the same order in order</li>
 * </ul>
 */
@Service
public class KafkaOrderProducer {

    private static final Logger log = LoggerFactory.getLogger(KafkaOrderProducer.class);

    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;
    private final Counter kafkaSentCounter;
    private final Counter kafkaFailedCounter;

    public KafkaOrderProducer(KafkaTemplate<String, OrderEvent> kafkaTemplate, MeterRegistry meterRegistry) {
        this.kafkaTemplate = kafkaTemplate;
        this.kafkaSentCounter = Counter.builder("kafka.messages.sent")
                .tag("topic", KafkaConfig.ORDERS_TOPIC)
                .description("Number of order events sent to Kafka")
                .register(meterRegistry);
        this.kafkaFailedCounter = Counter.builder("kafka.messages.failed")
                .tag("topic", KafkaConfig.ORDERS_TOPIC)
                .description("Number of Kafka send failures")
                .register(meterRegistry);
    }

    // ---------------------------------------------------------------
    // Async send (recommended for most cases)
    // ---------------------------------------------------------------

    /**
     * Publish an order event to Kafka asynchronously.
     *
     * <p>The CompletableFuture allows the caller to attach success/failure callbacks
     * without blocking the calling thread. This is the recommended approach in
     * high-throughput services.
     *
     * @param event the order event to publish
     * @return CompletableFuture that completes with metadata on success
     */
    public CompletableFuture<SendResult<String, OrderEvent>> publishOrderEventAsync(OrderEvent event) {
        String topic = KafkaConfig.ORDERS_TOPIC;
        String partitionKey = event.getOrderReference(); // ensures ordering per order

        log.info("Publishing order event to Kafka: topic={} key={} type={}",
                topic, partitionKey, event.getEventType());

        CompletableFuture<SendResult<String, OrderEvent>> future =
                kafkaTemplate.send(topic, partitionKey, event);

        future.whenComplete((result, ex) -> {
            if (ex == null) {
                kafkaSentCounter.increment();
                log.info("Kafka send SUCCESS: topic={} partition={} offset={}",
                        result.getRecordMetadata().topic(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            } else {
                kafkaFailedCounter.increment();
                log.error("Kafka send FAILED: topic={} key={} error={}",
                        topic, partitionKey, ex.getMessage(), ex);
            }
        });

        return future;
    }

    // ---------------------------------------------------------------
    // Synchronous send (for critical paths)
    // ---------------------------------------------------------------

    /**
     * Publish an order event to Kafka and wait for broker acknowledgement.
     *
     * <p>Use this when you need to guarantee the message was received by Kafka
     * before returning (e.g. in a transactional context). Slower but safer.
     *
     * @throws RuntimeException if the send fails after retries
     */
    public void publishOrderEventSync(OrderEvent event) {
        CompletableFuture<SendResult<String, OrderEvent>> future = publishOrderEventAsync(event);
        try {
            // Block until Kafka acknowledges (with a 30-second timeout)
            future.get(30, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            kafkaFailedCounter.increment();
            throw new RuntimeException("Synchronous Kafka publish failed for order: " + event.getOrderReference(), e);
        }
    }

    // ---------------------------------------------------------------
    // DLT republish
    // ---------------------------------------------------------------

    /**
     * Send an event directly to the Dead Letter Topic for manual investigation.
     * Use when an event cannot be processed and you want to capture it for analysis.
     */
    public void publishToDlt(OrderEvent event, String failureReason) {
        log.warn("Publishing to DLT: orderRef={} reason={}", event.getOrderReference(), failureReason);
        kafkaTemplate.send(KafkaConfig.ORDERS_DLT, event.getOrderReference(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("CRITICAL: Failed to publish to DLT for order {}", event.getOrderReference(), ex);
                    } else {
                        log.info("Published to DLT: orderRef={} partition={} offset={}",
                                event.getOrderReference(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}
