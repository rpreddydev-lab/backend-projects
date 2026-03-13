package com.kafka.masterclass.consumer;

import com.kafka.masterclass.model.OrderEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Idempotent Consumer — Concept: Exactly-Once Processing
 *
 * Problem: Kafka guarantees AT-LEAST-ONCE delivery by default.
 * A consumer crash after processing but before committing the offset
 * will cause the broker to redeliver the message. The consumer may
 * process the same message multiple times.
 *
 * Solution: Before processing, check if the messageId has already been
 * processed. If yes, skip. If no, process + store messageId in Redis.
 *
 * This gives EXACTLY-ONCE processing semantics at the application layer.
 *
 * Redis TTL:
 *  The messageId key is stored with a TTL (default 24h). This bounds
 *  the memory usage while covering the realistic redelivery window.
 *
 * Idempotency key choices:
 *  - message.messageId (UUID set by producer) — best option
 *  - topic + partition + offset — always unique but not portable across resets
 * business ID (orderId) — risk: legitimate re-processing of same orderId
 */
@Component
@ConditionalOnBean(RedisTemplate.class)
public class IdempotentConsumer {

    private static final Logger log = LoggerFactory.getLogger(IdempotentConsumer.class);
    private static final String PROCESSED_PREFIX = "kafka:processed:";

    private final RedisTemplate<String, String> redisTemplate;

    @Value("${app.idempotency.ttl-seconds:86400}")
    private long ttlSeconds;

    public IdempotentConsumer(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @KafkaListener(
            topics           = "${app.kafka.topics.orders}",
            groupId          = "idempotent-consumer-group",
            containerFactory = "orderListenerContainerFactory"
    )
    public void consume(
            @Payload OrderEvent order,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET)             long offset,
            Acknowledgment acknowledgment) {

        String idempotencyKey = PROCESSED_PREFIX + order.getMessageId();

        // SETNX (Set if Not eXists) — atomic Redis operation
        Boolean isNew = redisTemplate.opsForValue()
                .setIfAbsent(idempotencyKey, "1", Duration.ofSeconds(ttlSeconds));

        if (Boolean.FALSE.equals(isNew)) {
            // Already processed — skip silently
            log.info("[IDEMPOTENT] Duplicate detected — skipping order [{}] messageId={}",
                    order.getOrderId(), order.getMessageId());
            acknowledgment.acknowledge();
            return;
        }

        try {
            log.info("[IDEMPOTENT] Processing NEW order [{}] partition={} offset={}",
                    order.getOrderId(), partition, offset);

            // ── actual processing ──────────────────────────────────────────
            processOrder(order);
            // ──────────────────────────────────────────────────────────────

            acknowledgment.acknowledge();
            log.info("[IDEMPOTENT] Order [{}] processed and marked as seen", order.getOrderId());

        } catch (Exception e) {
            // If processing fails, remove the key so it can be retried
            redisTemplate.delete(idempotencyKey);
            log.error("[IDEMPOTENT] Processing failed for [{}], removed idempotency key: {}",
                    order.getOrderId(), e.getMessage());
            throw e;
        }
    }

    private void processOrder(OrderEvent order) {
        // Simulate business logic
        log.debug("[IDEMPOTENT] Business logic for order [{}]", order.getOrderId());
    }

    /**
     * Check if a messageId was already processed (useful for testing/monitoring)
     */
    public boolean isProcessed(String messageId) {
        return Boolean.TRUE.equals(
                redisTemplate.hasKey(PROCESSED_PREFIX + messageId));
    }
}
