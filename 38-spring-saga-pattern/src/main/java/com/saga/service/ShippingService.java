package com.saga.service;

import com.saga.event.InventoryResultEvent;
import com.saga.event.ShippingResultEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Simulates order shipping (always succeeds in this simulation).
 */
@Service
public class ShippingService {

    private static final Logger log = LoggerFactory.getLogger(ShippingService.class);

    public ShippingResultEvent shipOrder(InventoryResultEvent inventoryEvent) {
        log.info("Shipping order {}", inventoryEvent.getOrderId());
        String trackingId = "TRK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("Shipping success for order {}: trackingId={}", inventoryEvent.getOrderId(), trackingId);
        return new ShippingResultEvent(
                UUID.randomUUID().toString(),
                inventoryEvent.getOrderId(),
                inventoryEvent.getCorrelationId(),
                true,
                trackingId,
                null
        );
    }
}
