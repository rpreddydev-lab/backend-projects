package com.redis.masterclass.stream;

import com.redis.masterclass.model.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * OrderStreamConsumer — Concept: Redis Streams Consumer Groups
 *
 * Consumer Groups allow multiple consumers to share a stream:
 *   - Each message is delivered to EXACTLY ONE consumer in the group.
 *   - Each consumer has its own "pending entries list" (PEL).
 *   - XACK removes a message from the PEL after processing.
 *   - XPENDING shows unacknowledged messages (for redelivery/monitoring).
 *   - XAUTOCLAIM reclaims messages idle > N ms (handles crashed consumers).
 *
 * Commands:
 *   XGROUP CREATE stream group $ MKSTREAM — create group, start from latest
 *   XGROUP CREATE stream group 0           — create group, start from beginning
 *   XREADGROUP GROUP group consumer COUNT n STREAMS stream >
 *     ">" = read NEW messages (not yet delivered to this group)
 *     "0" = re-read pending messages for this consumer (for redelivery)
 *   XACK stream group id                   — acknowledge processed message
 *   XPENDING stream group - + count        — inspect pending messages
 *
 * Exactly-once semantics:
 *   Redis Streams is at-least-once delivery. Achieve exactly-once at the
 *   application level: store the stream entry ID in your DB atomically with
 *   the business operation (idempotency key pattern).
 */
@Service
public class OrderStreamConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderStreamConsumer.class);

    private static final String CONSUMER_GROUP = "order-processors";
    private static final String CONSUMER_NAME  = "consumer-1";

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    @Value("${app.redis.keys.stream:masterclass:orders}")
    private String streamKey;

    public OrderStreamConsumer(RedisTemplate<String, Object> redisTemplate,
                                StringRedisTemplate stringRedisTemplate) {
        this.redisTemplate = redisTemplate;
        this.stringRedisTemplate = stringRedisTemplate;
        initConsumerGroup();
    }

    /**
     * Create the consumer group if it doesn't exist.
     * XGROUP CREATE masterclass:orders order-processors $ MKSTREAM
     * "$" means "start delivering new messages only" (skip existing entries).
     * "0" means "start from the beginning" (re-read all historical entries).
     */
    private void initConsumerGroup() {
        try {
            redisTemplate.opsForStream().createGroup(streamKey, ReadOffset.latest(), CONSUMER_GROUP);
            log.info("[STREAM] Created consumer group '{}' on '{}'", CONSUMER_GROUP, streamKey);
        } catch (Exception e) {
            // Group already exists — normal on restart
            log.debug("[STREAM] Consumer group '{}' already exists: {}", CONSUMER_GROUP, e.getMessage());
        }
    }

    /**
     * Poll for new messages every 2 seconds.
     * XREADGROUP GROUP order-processors consumer-1 COUNT 10 STREAMS masterclass:orders >
     *
     * ">" reads messages not yet delivered to this group.
     * Each message is automatically added to the consumer's PEL until XACKed.
     */
    @Scheduled(fixedDelay = 2000)
    public void pollOrders() {
        try {
            List<MapRecord<String, Object, Object>> records =
                    redisTemplate.opsForStream().read(
                            Consumer.from(CONSUMER_GROUP, CONSUMER_NAME),
                            org.springframework.data.redis.connection.stream.StreamReadOptions
                                    .empty().count(10),
                            StreamOffset.create(streamKey, ReadOffset.lastConsumed()));

            if (records == null || records.isEmpty()) return;

            for (MapRecord<String, Object, Object> record : records) {
                processRecord(record);
            }
        } catch (Exception e) {
            log.error("[STREAM] Error polling orders: {}", e.getMessage());
        }
    }

    private void processRecord(MapRecord<String, Object, Object> record) {
        try {
            Map<Object, Object> body = record.getValue();
            String orderId = String.valueOf(body.get("orderId"));
            String status  = String.valueOf(body.get("status"));

            log.info("[STREAM] Processing order={} status={} entryId={}",
                    orderId, status, record.getId());

            // Simulate processing...
            // In production: call order service, update DB, trigger notifications

            // XACK — acknowledge successful processing
            redisTemplate.opsForStream().acknowledge(streamKey, CONSUMER_GROUP, record.getId());
            log.debug("[STREAM] XACK {} {}", CONSUMER_GROUP, record.getId());

        } catch (Exception e) {
            // Do NOT ack — message stays in PEL for redelivery or XCLAIM recovery
            log.error("[STREAM] Failed to process record {}: {}", record.getId(), e.getMessage());
        }
    }

    /**
     * Read pending messages for this consumer (messages delivered but not yet acked).
     * XREADGROUP GROUP order-processors consumer-1 COUNT 10 STREAMS masterclass:orders 0
     * "0" re-reads pending entries for THIS consumer.
     */
    public List<MapRecord<String, Object, Object>> getPendingMessages() {
        try {
            return redisTemplate.opsForStream().read(
                    Consumer.from(CONSUMER_GROUP, CONSUMER_NAME),
                    org.springframework.data.redis.connection.stream.StreamReadOptions
                            .empty().count(100),
                    StreamOffset.create(streamKey, ReadOffset.from("0")));
        } catch (Exception e) {
            log.error("[STREAM] Error reading pending: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * Get stream length.
     * XLEN masterclass:orders
     */
    public Long getStreamLength() {
        return redisTemplate.opsForStream().size(streamKey);
    }
}
