package com.ddd.domain.event;

import java.time.Instant;

/**
 * Marker interface for all domain events.
 *
 * <p>Domain events represent something that happened in the domain.
 * They are immutable facts, named in past tense.</p>
 */
public interface DomainEvent {
    String eventType();
    Instant occurredAt();
}
