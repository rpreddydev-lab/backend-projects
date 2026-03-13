package com.native2.domain;

/** Order lifecycle states. Enum values serialized as strings in DB. */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED
}
