package com.websocket.controller;

import com.websocket.model.Notification;
import com.websocket.service.NotificationService;
import com.websocket.service.SessionRegistry;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.Map;

/**
 * REST + STOMP controller for notifications and session management.
 *
 * <p>HTTP endpoints allow the backend (or admin UI) to push notifications
 * to WebSocket clients without them needing to send a message first.
 */
@RestController
@RequestMapping("/api")
public class NotificationController {

    private final NotificationService notificationService;
    private final SessionRegistry sessionRegistry;

    public NotificationController(NotificationService notificationService,
                                   SessionRegistry sessionRegistry) {
        this.notificationService = notificationService;
        this.sessionRegistry = sessionRegistry;
    }

    /**
     * Broadcast a notification to all connected WebSocket clients.
     */
    @PostMapping("/notifications/broadcast")
    public ResponseEntity<Map<String, Object>> broadcast(@RequestBody Map<String, String> body) {
        String title = body.getOrDefault("title", "System Notification");
        String message = body.getOrDefault("message", "");
        Notification.Level level = Notification.Level.valueOf(
                body.getOrDefault("level", "INFO").toUpperCase());
        notificationService.broadcast(title, message, level);
        return ResponseEntity.ok(Map.of("status", "sent", "recipients", sessionRegistry.count()));
    }

    /**
     * Send a notification to a specific user.
     */
    @PostMapping("/notifications/user/{username}")
    public ResponseEntity<Map<String, String>> notifyUser(@PathVariable String username,
                                                           @RequestBody Map<String, String> body) {
        String title = body.getOrDefault("title", "Notification");
        String message = body.getOrDefault("message", "");
        Notification.Level level = Notification.Level.valueOf(
                body.getOrDefault("level", "INFO").toUpperCase());
        notificationService.sendToUser(username, title, message, level);
        return ResponseEntity.ok(Map.of("status", "sent", "user", username));
    }

    /**
     * Get the count of active WebSocket sessions.
     */
    @GetMapping("/sessions/count")
    public ResponseEntity<Map<String, Integer>> sessionCount() {
        return ResponseEntity.ok(Map.of("count", sessionRegistry.count()));
    }

    /**
     * Check whether a specific user has an active WebSocket connection.
     */
    @GetMapping("/sessions/user/{username}/connected")
    public ResponseEntity<Map<String, Object>> isUserConnected(@PathVariable String username) {
        return ResponseEntity.ok(Map.of(
                "username", username,
                "connected", sessionRegistry.isConnected(username)));
    }
}
