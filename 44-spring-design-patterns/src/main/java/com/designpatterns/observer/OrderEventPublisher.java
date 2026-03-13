package com.designpatterns.observer;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Subject in the Observer pattern.
 * Spring automatically injects all OrderEventListener beans.
 */
@Service
@RequiredArgsConstructor
public class OrderEventPublisher {

    private final List<OrderEventListener> listeners;

    public void placeOrder(String orderId, String customerId, double amount) {
        listeners.forEach(l -> l.onOrderPlaced(orderId, customerId, amount));
    }

    public List<String> getListeners() {
        return listeners.stream().map(OrderEventListener::getName).toList();
    }
}
