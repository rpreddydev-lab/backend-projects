package com.designpatterns.factory;

import org.springframework.stereotype.Component;

/**
 * Factory Method pattern — creates Notification instances by type.
 * This is the concrete creator registered as a Spring bean.
 */
@Component
public class NotificationFactory {

    public Notification create(String type) {
        return switch (type.toUpperCase()) {
            case "EMAIL" -> new EmailNotification();
            case "SMS"   -> new SmsNotification();
            case "PUSH"  -> new PushNotification();
            default -> throw new IllegalArgumentException("Unknown notification type: " + type);
        };
    }
}
