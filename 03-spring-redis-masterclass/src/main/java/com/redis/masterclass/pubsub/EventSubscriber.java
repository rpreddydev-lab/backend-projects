package com.redis.masterclass.pubsub;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;

/**
 * EventSubscriber — Concept: Redis Pub/Sub Subscriber
 *
 * MessageListener.onMessage() is called by the RedisMessageListenerContainer
 * for each message published to the subscribed channels or patterns.
 *
 * How Pub/Sub works:
 *   SUBSCRIBE channel       — block and listen for messages
 *   PSUBSCRIBE pattern*     — subscribe to all matching channels
 *   PUBLISH channel message — send message to all subscribers
 *
 * Key properties of Redis Pub/Sub:
 *   - Fire-and-forget: no persistence, no acknowledgement
 *   - If subscriber is offline, message is lost (use Streams for durability)
 *   - All subscribers on a channel get every message (broadcast, not queue)
 *   - Patterns use glob syntax: *, ?, [abc]
 *
 * In PubSubConfig, this bean is wired as:
 *   new MessageListenerAdapter(subscriber, "onMessage")
 * The container calls subscriber.onMessage(message, channel) for every
 * event published to "masterclass:events".
 */
@Component
public class EventSubscriber implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(EventSubscriber.class);

    /** In-memory buffer of recent events for demo/health-check purposes. */
    private final List<String> recentEvents = new CopyOnWriteArrayList<>();
    private static final int MAX_RECENT = 50;

    /**
     * Called by Spring Data Redis container when a message arrives.
     *
     * @param message raw bytes of the message body
     * @param pattern raw bytes of the channel name (or pattern if PSUBSCRIBE)
     */
    @Override
    public void onMessage(Message message, byte[] pattern) {
        String channel = pattern != null
                ? new String(pattern, StandardCharsets.UTF_8)
                : "unknown";
        String body = new String(message.getBody(), StandardCharsets.UTF_8);

        log.info("[PUBSUB] Received on channel='{}' body='{}'", channel, body);

        // Buffer the last N events
        if (recentEvents.size() >= MAX_RECENT) {
            recentEvents.remove(0);
        }
        recentEvents.add("[" + channel + "] " + body);

        // Route event to specific handlers
        handleEvent(channel, body);
    }

    private void handleEvent(String channel, String body) {
        if (body.contains("PRODUCT_UPDATED")) {
            log.debug("[PUBSUB] → product-update handler: {}", body);
        } else if (body.contains("ORDER_PLACED")) {
            log.debug("[PUBSUB] → order handler: {}", body);
        } else if (body.contains("STOCK_LOW")) {
            log.warn("[PUBSUB] ⚠ Low-stock alert: {}", body);
        } else {
            log.debug("[PUBSUB] → generic handler: {}", body);
        }
    }

    /** Returns the last up-to-50 received events for monitoring/demo. */
    public List<String> getRecentEvents() {
        return List.copyOf(recentEvents);
    }

    public int getTotalReceived() {
        return recentEvents.size();
    }
}
