package com.designpatterns.observer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component @Slf4j
public class EmailAlertListener implements OrderEventListener {
    @Override public String getName() { return "EmailAlert"; }
    @Override
    public void onOrderPlaced(String orderId, String customerId, double amount) {
        log.info("[EmailAlert] Order {} placed by {} for ${}", orderId, customerId, amount);
    }
}
