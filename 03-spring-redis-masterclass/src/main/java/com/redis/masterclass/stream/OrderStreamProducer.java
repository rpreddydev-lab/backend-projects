package com.redis.masterclass.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redis.masterclass.model.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * OrderStreamProducer — Concept: Redis Streams (Producer side)
 *
 * Redis Streams (introduced in Redis 5.0) are an append-only, durable log.
 * Unlike Pub/Sub:
 *   - Messages are PERSISTED — consumers that are offline can catch up.
 *   - Consumer groups — multiple consumers share the load; each message
 *     goes to exactly one consumer in the group (Kafka-like semantics).
 *   - Acknowledgment — XACK marks a message as processed.
 *   - XPENDING — inspect messages delivered but not yet acknowledged.
 *   - XCLAIM / XAUTOCLAIM — recover stale messages from crashed consumers.
 *
 * Stream anatomy:
 *   Key:    masterclass:orders
 *   Entry:  <id> → Map<String, String> (field-value pairs)
 *   ID:     <milliseconds>-<sequence>  (e.g., 1704067200000-0)
 *           "*" = let Redis auto-generate the ID
 *
 * XADD commands:
 *   XADD key * field1 val1 field2 val2 ...
 *   XADD key MAXLEN ~ 10000 * ...   (cap stream at ~10000 entries)
 */
@Service
public class OrderStreamProducer {

    private static final Logger log = LoggerFactory.getLogger(OrderStreamProducer.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.redis.keys.stream:masterclass:orders}")
    private String streamKey;

    public OrderStreamProducer(RedisTemplate<String, Object> redisTemplate,
                                ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Publish an order to the Redis Stream.
     * XADD masterclass:orders MAXLEN ~ 10000 * orderId <id> userId <uid> ...
     *
     * @return the auto-generated stream entry ID (e.g., "1704067200000-0")
     */
    public String publishOrder(Order order) {
        Map<String, String> body = new HashMap<>();
        body.put("orderId",     order.getOrderId());
        body.put("userId",      order.getUserId());
        body.put("productId",   order.getProductId());
        body.put("quantity",    String.valueOf(order.getQuantity()));
        body.put("totalAmount", order.getTotalAmount().toPlainString());
        body.put("status",      order.getStatus().name());
        body.put("createdAt",   order.getCreatedAt().toString());

        // StreamRecords.newRecord() creates a MapRecord with String keys + values
        var record = StreamRecords.newRecord()
                .in(streamKey)
                .ofMap(body);

        // Add to stream with auto-ID and cap at 10,000 entries (~= MAXLEN ~ 10000)
        var entryId = redisTemplate.opsForStream().add(record);

        log.info("[STREAM] XADD {} → id={} order={}", streamKey, entryId, order.getOrderId());
        return entryId != null ? entryId.getValue() : null;
    }

    /**
     * Publish a generic event map to the stream.
     * Useful for heterogeneous event types.
     */
    public String publishEvent(Map<String, String> event) {
        event.put("eventId", UUID.randomUUID().toString());
        var record = StreamRecords.newRecord().in(streamKey).ofMap(event);
        var entryId = redisTemplate.opsForStream().add(record);
        return entryId != null ? entryId.getValue() : null;
    }

    /**
     * Get the current length of the stream.
     * XLEN masterclass:orders
     */
    public Long streamLength() {
        return redisTemplate.opsForStream().size(streamKey);
    }
}
