package com.designpatterns.observer;

/**
 * Observer pattern — event listener interface.
 */
public interface OrderEventListener {
    void onOrderPlaced(String orderId, String customerId, double amount);
    String getName();
}
