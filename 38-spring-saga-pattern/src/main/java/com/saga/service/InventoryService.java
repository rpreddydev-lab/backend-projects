package com.saga.service;

import com.saga.event.InventoryResultEvent;
import com.saga.event.PaymentResultEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Simulates inventory reservation.
 * Business rule: quantities over 100 cannot be reserved.
 */
@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);
    private static final int MAX_QUANTITY = 100;

    public InventoryResultEvent reserveInventory(PaymentResultEvent paymentEvent, int quantity) {
        log.info("Reserving inventory for order {} (qty={})", paymentEvent.getOrderId(), quantity);
        boolean success = quantity <= MAX_QUANTITY;
        String failureReason = success ? null : "Inventory unavailable: quantity exceeds stock limit";
        String reservationId = success ? "RES-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase() : null;
        log.info("Inventory result for order {}: success={}", paymentEvent.getOrderId(), success);
        return new InventoryResultEvent(
                UUID.randomUUID().toString(),
                paymentEvent.getOrderId(),
                paymentEvent.getCorrelationId(),
                success,
                reservationId,
                failureReason
        );
    }
}
