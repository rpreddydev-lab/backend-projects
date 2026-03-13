package com.websocket.service;

import com.websocket.model.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/**
 * Service for sending server-initiated notifications to WebSocket clients.
 *
 * <p>Supports:
 * <ul>
 *   <li>Broadcast to all subscribers of {@code /topic/notifications}</li>
 *   <li>User-targeted delivery via {@code /user/{username}/queue/notifications}</li>
 * </ul>
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final Optional<RedisMessagePublisher> redisPublisher;

    public NotificationService(SimpMessagingTemplate messagingTemplate,
                                Optional<RedisMessagePublisher> redisPublisher) {
        this.messagingTemplate = messagingTemplate;
        this.redisPublisher = redisPublisher;
    }

    /**
     * Send a notification to a specific user (user-targeted queue).
     */
    public void sendToUser(String username, String title, String message, Notification.Level level) {
        Notification notification = new Notification(
                UUID.randomUUID().toString(), title, message, level, username);
        messagingTemplate.convertAndSendToUser(username, "/queue/notifications", notification);
        redisPublisher.ifPresent(p -> p.publishNotification(notification));
        log.info("Sent notification to user={}: {}", username, title);
    }

    /**
     * Broadcast a notification to all connected clients.
     */
    public void broadcast(String title, String message, Notification.Level level) {
        Notification notification = new Notification(
                UUID.randomUUID().toString(), title, message, level, null);
        messagingTemplate.convertAndSend("/topic/notifications", notification);
        redisPublisher.ifPresent(p -> p.publishNotification(notification));
        log.info("Broadcast notification: {}", title);
    }
}
