package com.designpatterns.factory;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class EmailNotification implements Notification {
    @Override public String getType() { return "EMAIL"; }
    @Override
    public String send(String recipient, String message) {
        log.info("Sending EMAIL to {}: {}", recipient, message);
        return "EMAIL sent to %s: %s".formatted(recipient, message);
    }
}
