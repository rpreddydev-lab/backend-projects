package com.designpatterns.factory;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class SmsNotification implements Notification {
    @Override public String getType() { return "SMS"; }
    @Override
    public String send(String recipient, String message) {
        log.info("Sending SMS to {}: {}", recipient, message);
        return "SMS sent to %s: %s".formatted(recipient, message);
    }
}
