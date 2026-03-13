package com.ddd.domain.event;

import com.ddd.domain.model.Money;

import java.time.Instant;

/** Raised when an order is confirmed. */
public record OrderConfirmedEvent(
        Long orderId,
        String customerId,
        Money totalAmount,
        Instant occurredAt
) implements DomainEvent {

    @Override
    public String eventType() { return "ORDER_CONFIRMED"; }
}
