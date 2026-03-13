package com.kafka.masterclass.model;

public enum OrderStatus {
    CREATED,
    CONFIRMED,
    PAYMENT_PENDING,
    PAYMENT_FAILED,
    SHIPPED,
    DELIVERED,
    CANCELLED,
    REFUNDED
}
