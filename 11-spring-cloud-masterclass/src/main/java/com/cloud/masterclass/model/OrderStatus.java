package com.cloud.masterclass.model;

/**
 * Order lifecycle states.
 *
 * <p>State transitions:
 * <pre>
 *   PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED
 *                                    ↘ FAILED
 *                     ↘ CANCELLED
 * </pre>
 *
 * <p>Each transition publishes an SNS notification and a Kafka event.
 */
public enum OrderStatus {

    /** Order received, awaiting payment confirmation */
    PENDING,

    /** Payment confirmed, order accepted */
    CONFIRMED,

    /** Warehouse is preparing the shipment */
    PROCESSING,

    /** Shipment dispatched */
    SHIPPED,

    /** Delivered to the customer */
    DELIVERED,

    /** Order cancelled before shipping */
    CANCELLED,

    /** Processing failed — check DLQ in SQS */
    FAILED
}
