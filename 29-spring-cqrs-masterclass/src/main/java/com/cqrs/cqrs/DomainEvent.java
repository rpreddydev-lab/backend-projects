package com.cqrs.cqrs;

/**
 * Marker interface for all Domain Events.
 *
 * Events represent something that HAS HAPPENED (past tense).
 * Naming convention: noun + past-verb (e.g. OrderPlacedEvent, OrderShippedEvent).
 * Events are immutable — they record facts and must never be modified.
 */
public interface DomainEvent {

    /** The aggregate ID that produced this event. */
    String getAggregateId();

    /** Logical event type name, used for serialization into the EventStore. */
    String getEventType();
}
