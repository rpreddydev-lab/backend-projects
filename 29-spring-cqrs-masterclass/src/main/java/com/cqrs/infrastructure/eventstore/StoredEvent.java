package com.cqrs.infrastructure.eventstore;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * StoredEvent — a serialized domain event persisted in the append-only EventStore.
 *
 * Key properties of an event store:
 *   - Append-only: events are never updated or deleted
 *   - Ordered: sequence number ensures replay order within an aggregate
 *   - Typed: eventType enables deserialisation to the correct event class
 *
 * The eventPayload stores a simplified JSON-like string for this demo.
 * In production this would be full JSON serialization (Jackson).
 */
@Entity
@Table(name = "stored_events",
       indexes = {
           @Index(name = "idx_aggregate_id", columnList = "aggregateId"),
           @Index(name = "idx_event_type",   columnList = "eventType")
       })
public class StoredEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String aggregateId;

    @Column(nullable = false)
    private String aggregateType;

    @Column(nullable = false)
    private String eventType;

    @Column(nullable = false, length = 4000)
    private String eventPayload;

    @Column(nullable = false)
    private LocalDateTime occurredAt;

    @Column(nullable = false)
    private long sequenceNumber;

    protected StoredEvent() {}

    public StoredEvent(String aggregateId, String aggregateType, String eventType,
                       String eventPayload, long sequenceNumber) {
        this.aggregateId    = aggregateId;
        this.aggregateType  = aggregateType;
        this.eventType      = eventType;
        this.eventPayload   = eventPayload;
        this.occurredAt     = LocalDateTime.now();
        this.sequenceNumber = sequenceNumber;
    }

    public Long getId()              { return id; }
    public String getAggregateId()   { return aggregateId; }
    public String getAggregateType() { return aggregateType; }
    public String getEventType()     { return eventType; }
    public String getEventPayload()  { return eventPayload; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public long getSequenceNumber()  { return sequenceNumber; }
}
