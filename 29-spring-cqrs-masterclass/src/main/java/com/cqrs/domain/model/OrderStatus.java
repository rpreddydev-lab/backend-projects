package com.cqrs.domain.model;

/**
 * OrderStatus — lifecycle states of an Order aggregate.
 *
 * Valid transitions:
 *   PENDING → CONFIRMED → SHIPPED → DELIVERED
 *   PENDING → CANCELLED
 *   CONFIRMED → CANCELLED
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED
}
