package com.kafka.masterclass.retry;

import com.kafka.masterclass.dlq.DlqPublisher;
import com.kafka.masterclass.model.OrderEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Retryable Consumer — Concept: Manual Retry with Exponential Back-off
 *
 * Two retry strategies in Spring Kafka:
 *
 *  A) Container-level retry (recommended — implemented in KafkaConsumerConfig)
 *     DefaultErrorHandler with ExponentialBackOffWithMaxRetries.
 *     The container intercepts the exception, waits, and calls the listener again.
 *     After exhausting retries, DeadLetterPublishingRecoverer writes to DLQ.
 *
 *  B) Application-level retry (this class)
 *     Retry logic is embedded in the listener itself.
 *     The consumer commits the offset only after success.
 *     Gives fine-grained control over retry conditions.
 *
 *  Retry Topic Pattern (this class):
 *   - Primary topic: orders
 *   - Retry topic: orders.retry (consumed by this class)
 *   - DLQ topic: orders.dlq (final destination after retries exhausted)
 *
 *  Flow:
 *   orders → OrderConsumer fails → publishes to orders.retry with retryCount+1
 *   orders.retry → RetryableConsumer — if retryCount > max → publish to orders.dlq
 *
 * This is the Netflix-style retry topic pattern used in production.
 */
@Component
public class RetryableConsumer {

    private static final Logger log = LoggerFactory.getLogger(RetryableConsumer.class);
    private static final int MAX_RETRY_ATTEMPTS = 3;

    private final DlqPublisher dlqPublisher;

    public RetryableConsumer(DlqPublisher dlqPublisher) {
        this.dlqPublisher = dlqPublisher;
    }

    @KafkaListener(
            topics           = "${app.kafka.topics.orders-retry}",
            groupId          = "order-retry-group",
            containerFactory = "orderListenerContainerFactory"
    )
    public void consumeRetry(
            @Payload OrderEvent order,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET)             long offset,
            Acknowledgment acknowledgment) {

        log.info("[RETRY] Processing retry attempt #{} for order [{}] partition={} offset={}",
                order.getRetryCount(), order.getOrderId(), partition, offset);

        if (order.getRetryCount() >= MAX_RETRY_ATTEMPTS) {
            log.warn("[RETRY] Max retries ({}) exceeded for order [{}] — routing to DLQ",
                    MAX_RETRY_ATTEMPTS, order.getOrderId());
            dlqPublisher.publishToDlq(order, "Max retry attempts exceeded");
            acknowledgment.acknowledge();
            return;
        }

        try {
            // Re-attempt processing
            processWithRetry(order);
            acknowledgment.acknowledge();
            log.info("[RETRY] Order [{}] succeeded on retry #{}", order.getOrderId(), order.getRetryCount());

        } catch (TransientException e) {
            // Transient error — increment counter and re-publish to retry topic
            log.warn("[RETRY] Transient error on order [{}] (attempt #{}): {}",
                    order.getOrderId(), order.getRetryCount(), e.getMessage());
            order.setRetryCount(order.getRetryCount() + 1);
            dlqPublisher.publishToRetry(order);
            acknowledgment.acknowledge(); // commit so we don't re-consume THIS record

        } catch (Exception e) {
            // Non-transient error — go straight to DLQ
            log.error("[RETRY] Non-transient error for order [{}] — sending to DLQ: {}",
                    order.getOrderId(), e.getMessage());
            dlqPublisher.publishToDlq(order, e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    private void processWithRetry(OrderEvent order) {
        // Simulate occasional transient failures for demo
        if (order.getRetryCount() < 2 && "FLAKY_PRODUCT".equals(order.getProductId())) {
            throw new TransientException("External service temporarily unavailable");
        }
        log.debug("[RETRY] Order [{}] processed successfully", order.getOrderId());
    }

    /** Marker for retryable (transient) errors — non-transient go straight to DLQ */
    public static class TransientException extends RuntimeException {
        public TransientException(String message) { super(message); }
    }
}
