package com.ddd.domain.model;

/**
 * Value Object: Order status as an enum.
 * Makes state transitions explicit and type-safe.
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case PENDING   -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == SHIPPED   || next == CANCELLED;
            case SHIPPED   -> next == DELIVERED;
            default        -> false;
        };
    }
}
