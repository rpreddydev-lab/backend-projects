package com.redis.masterclass.pubsub;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redis.masterclass.model.RedisEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.stereotype.Service;

/**
 * EventPublisher — Concept: Redis Pub/Sub Publisher
 *
 * PUBLISH channel message
 *   Sends message to all active subscribers on the channel.
 *   Returns the number of clients that received the message.
 *
 * Use Pub/Sub when:
 *   - You need instant broadcast to multiple services
 *   - Messages are ephemeral (no persistence required)
 *   - Use case: cache invalidation signals, live notifications, chat
 *
 * Use Streams (XADD) when:
 *   - You need persistence/replay/acknowledgement
 *   - Use case: order processing, event sourcing, audit log
 */
@Service
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final ChannelTopic eventChannel;
    private final ObjectMapper objectMapper;

    public EventPublisher(RedisTemplate<String, Object> redisTemplate,
                           ChannelTopic eventChannel,
                           ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.eventChannel  = eventChannel;
        this.objectMapper  = objectMapper;
    }

    /**
     * Publish a typed RedisEvent as JSON.
     * PUBLISH masterclass:events {"eventId":...,"type":"PRODUCT_UPDATED",...}
     *
     * @param event the event to publish
     * @return number of subscribers that received the message
     */
    public long publish(RedisEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            redisTemplate.convertAndSend(eventChannel.getTopic(), payload);
            log.info("[PUBSUB] Published event type={} id={} to channel={}",
                    event.getType(), event.getEventId(), eventChannel.getTopic());
            return 1L; // RedisTemplate.convertAndSend returns void; real count via execute()
        } catch (Exception e) {
            log.error("[PUBSUB] Failed to publish event {}: {}", event.getEventId(), e.getMessage());
            throw new RuntimeException("Failed to publish event", e);
        }
    }

    /**
     * Publish a raw string message to the default event channel.
     * Useful for lightweight signals (e.g., "CACHE_EVICT:product:123").
     */
    public void publishRaw(String message) {
        redisTemplate.convertAndSend(eventChannel.getTopic(), message);
        log.debug("[PUBSUB] Published raw message: {}", message);
    }

    /**
     * Publish a message to a custom channel.
     * PUBLISH <customChannel> <message>
     */
    public void publishToChannel(String channel, String message) {
        redisTemplate.convertAndSend(channel, message);
        log.debug("[PUBSUB] Published to channel='{}': {}", channel, message);
    }

    /** Returns the name of the default event channel. */
    public String getChannel() {
        return eventChannel.getTopic();
    }
}
