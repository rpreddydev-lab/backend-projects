package com.ddd.domain.event;

import java.time.Instant;

/** Raised when an order is cancelled. */
public record OrderCancelledEvent(
        Long orderId,
        String customerId,
        String reason,
        Instant occurredAt
) implements DomainEvent {

    @Override
    public String eventType() { return "ORDER_CANCELLED"; }
}
