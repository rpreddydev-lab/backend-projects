package com.ddd.domain.event;

import java.time.Instant;

/** Raised when a new order is created. */
public record OrderPlacedEvent(
        String customerId,
        Instant occurredAt
) implements DomainEvent {

    @Override
    public String eventType() { return "ORDER_PLACED"; }
}
