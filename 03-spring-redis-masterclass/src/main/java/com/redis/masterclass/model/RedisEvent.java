package com.redis.masterclass.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * RedisEvent — messages published to a Pub/Sub channel.
 *
 * Channel: masterclass:events
 *
 * Demonstrates:
 *  - PUBLISH (send message to channel)
 *  - SUBSCRIBE / MessageListener (receive messages)
 *  - Pattern subscribe (PSUBSCRIBE masterclass:*)
 */
public class RedisEvent implements Serializable {

    public enum EventType {
        PRODUCT_UPDATED, ORDER_PLACED, USER_REGISTERED,
        STOCK_LOW, PRICE_CHANGED, SYSTEM_ALERT
    }

    private String eventId;
    private EventType type;
    private String payload;
    private String source;
    private LocalDateTime occurredAt;

    public RedisEvent() {}

    public RedisEvent(String eventId, EventType type, String payload, String source) {
        this.eventId = eventId;
        this.type = type;
        this.payload = payload;
        this.source = source;
        this.occurredAt = LocalDateTime.now();
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public EventType getType() { return type; }
    public void setType(EventType type) { this.type = type; }

    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime occurredAt) { this.occurredAt = occurredAt; }
}
