package com.paymentgateway.domain;

public enum PaymentStatus {
    INITIATED,
    PENDING,
    PROCESSING,
    AUTHORIZED,
    CAPTURED,
    COMPLETED,
    FAILED,
    CANCELLED,
    REFUNDING,
    REFUNDED,
    PARTIALLY_REFUNDED,
    DISPUTED,
    EXPIRED,
    CHARGEBACK
}
