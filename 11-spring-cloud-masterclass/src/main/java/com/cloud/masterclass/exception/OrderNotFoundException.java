package com.cloud.masterclass.exception;

/**
 * Thrown when an order is not found by reference in the database.
 */
public class OrderNotFoundException extends RuntimeException {

    private final String orderReference;

    public OrderNotFoundException(String orderReference) {
        super("Order not found: " + orderReference);
        this.orderReference = orderReference;
    }

    public String getOrderReference() {
        return orderReference;
    }
}
