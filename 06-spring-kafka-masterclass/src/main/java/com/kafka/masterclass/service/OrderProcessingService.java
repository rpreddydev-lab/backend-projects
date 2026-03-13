package com.kafka.masterclass.service;

import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Order Processing Service — core business logic invoked by consumers.
 *
 * Separated from consumer classes so it can be unit-tested without Kafka.
 * This is the "application layer" — Kafka is just the transport.
 */
@Service
public class OrderProcessingService {

    private static final Logger log = LoggerFactory.getLogger(OrderProcessingService.class);

    /**
     * Process an order event.
     * In production this would: validate, persist to DB, trigger downstream events.
     */
    public void process(OrderEvent order) {
        log.info("[SERVICE] Processing order [{}] status={} customerId={}",
                order.getOrderId(), order.getStatus(), order.getCustomerId());

        validateOrder(order);
        updateOrderState(order);

        log.info("[SERVICE] Order [{}] processed successfully", order.getOrderId());
    }

    private void validateOrder(OrderEvent order) {
        if (order.getQuantity() <= 0) {
            throw new IllegalArgumentException("Invalid quantity: " + order.getQuantity());
        }
        if (order.getPrice() <= 0) {
            throw new IllegalArgumentException("Invalid price: " + order.getPrice());
        }
    }

    private void updateOrderState(OrderEvent order) {
        // Simulate state update
        if (OrderStatus.CREATED == order.getStatus()) {
            log.debug("[SERVICE] Confirming order [{}]", order.getOrderId());
        }
    }
}
