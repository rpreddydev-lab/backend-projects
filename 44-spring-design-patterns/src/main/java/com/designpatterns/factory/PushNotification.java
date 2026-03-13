package com.designpatterns.factory;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class PushNotification implements Notification {
    @Override public String getType() { return "PUSH"; }
    @Override
    public String send(String recipient, String message) {
        log.info("Sending PUSH to {}: {}", recipient, message);
        return "PUSH sent to %s: %s".formatted(recipient, message);
    }
}
