package com.streaming.masterclass.service;

import com.streaming.masterclass.domain.Notification;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Notification service using per-user Sinks.
 *
 * Demonstrates:
 *  - Per-user hot publishers
 *  - Sinks.many().multicast() (no replay — real-time only)
 *  - tryEmitNext with backpressure
 */
@Service
public class NotificationService {

    /** Per-user notification sink; MULTICAST = no replay for late subscribers. */
    private final ConcurrentHashMap<String, Sinks.Many<Notification>> userSinks =
            new ConcurrentHashMap<>();

    /** Subscribe to notifications for a specific user. */
    public Flux<Notification> getNotificationsForUser(String userId) {
        return getUserSink(userId).asFlux();
    }

    /** Send a notification to a specific user. */
    public void notify(String userId, String title, String body, Notification.Priority priority) {
        Notification notification = new Notification(
                UUID.randomUUID().toString(), title, body, priority, userId);
        getUserSink(userId).tryEmitNext(notification);
    }

    /** Broadcast to all connected users. */
    public void broadcast(String title, String body, Notification.Priority priority) {
        userSinks.forEach((userId, sink) ->
                sink.tryEmitNext(new Notification(
                        UUID.randomUUID().toString(), title, body, priority, userId)));
    }

    /** Returns how many users have active subscriptions. */
    public int getActiveSubscriberCount() {
        return userSinks.size();
    }

    private Sinks.Many<Notification> getUserSink(String userId) {
        return userSinks.computeIfAbsent(userId, id ->
                Sinks.many().multicast().onBackpressureBuffer(100));
    }
}
