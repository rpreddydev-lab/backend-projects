package com.testing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;

/**
 * Async notification service — demonstrates Awaitility testing of async behaviour.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    // In-memory audit log — used in tests to verify async calls completed
    private final List<String> sentNotifications = new CopyOnWriteArrayList<>();

    @Async
    public void notifyOrderCreated(Long orderId, String email) {
        log.info("Sending order-created notification to {} for order {}", email, orderId);
        // Simulate slight processing delay
        try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        String notification = "ORDER_CREATED:orderId=" + orderId + ":email=" + email;
        sentNotifications.add(notification);
        log.info("Notification sent: {}", notification);
    }

    public List<String> getSentNotifications() {
        return List.copyOf(sentNotifications);
    }

    public void clearNotifications() {
        sentNotifications.clear();
    }
}
