package com.saga.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Tracks processed event IDs to ensure idempotent consumers.
 * Before processing an event, the consumer checks this table; if the ID
 * already exists, the event is a duplicate and is skipped.
 */
@Entity
@Table(name = "processed_events")
public class ProcessedEvent {

    @Id
    private String eventId;

    @Column(nullable = false)
    private String consumer;

    @Column(nullable = false)
    private Instant processedAt = Instant.now();

    public ProcessedEvent() {}

    public ProcessedEvent(String eventId, String consumer) {
        this.eventId = eventId;
        this.consumer = consumer;
    }

    public String getEventId() { return eventId; }
    public String getConsumer() { return consumer; }
    public Instant getProcessedAt() { return processedAt; }
}
