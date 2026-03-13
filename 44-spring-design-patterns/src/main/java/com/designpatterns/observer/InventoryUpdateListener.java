package com.designpatterns.observer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component @Slf4j
public class InventoryUpdateListener implements OrderEventListener {
    @Override public String getName() { return "InventoryUpdate"; }
    @Override
    public void onOrderPlaced(String orderId, String customerId, double amount) {
        log.info("[InventoryUpdate] Reserving stock for order {}", orderId);
    }
}
