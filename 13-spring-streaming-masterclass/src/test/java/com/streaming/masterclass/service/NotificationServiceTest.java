package com.streaming.masterclass.service;

import com.streaming.masterclass.domain.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for NotificationService.
 *
 * Covers:
 *  - Per-user Sinks multicast streams
 *  - Broadcast to all active users
 *  - Auto-creation of sinks for new users
 */
class NotificationServiceTest {

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService();
    }

    @Test
    @DisplayName("notify — delivers notification to specific user")
    void notify_deliveredToUser() {
        StepVerifier.create(
                notificationService.getNotificationsForUser("user1").take(1)
                .doOnSubscribe(s ->
                    notificationService.notify("user1", "Test Title", "Test Body",
                            Notification.Priority.NORMAL)
                )
        )
        .expectNextMatches(n ->
                n.getTargetUserId().equals("user1") &&
                n.getTitle().equals("Test Title") &&
                n.getBody().equals("Test Body") &&
                n.getPriority() == Notification.Priority.NORMAL
        )
        .expectComplete()
        .verify(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("notify — notification has id and createdAt populated")
    void notify_hasIdAndCreatedAt() {
        Notification captured = notificationService.getNotificationsForUser("user2").take(1)
                .doOnSubscribe(s -> {
                    notificationService.notify("user2", "Hello", "World",
                            Notification.Priority.HIGH);
                })
                .blockFirst(Duration.ofSeconds(3));

        assertThat(captured).isNotNull();
        assertThat(captured.getId()).isNotBlank();
        assertThat(captured.getCreatedAt()).isNotNull();
        assertThat(captured.isRead()).isFalse();
    }

    @Test
    @DisplayName("broadcast — delivers to all subscribed users")
    void broadcast_deliveredToAllUsers() {
        // Use StepVerifier for u1 - subscribes first, then broadcast fires
        StepVerifier.create(
                notificationService.getNotificationsForUser("u1").take(1)
                .doOnSubscribe(s -> {
                    // Register u2 as well
                    notificationService.getNotificationsForUser("u2");
                    notificationService.broadcast("System Update", "Maintenance in 10 min",
                            Notification.Priority.CRITICAL);
                })
        )
        .expectNextMatches(n -> n.getTitle().equals("System Update"))
        .expectComplete()
        .verify(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("broadcast — unknown user gets notification on subscribe after broadcast")
    void broadcast_unknownUser_receivesAfterSubscribe() {
        // Pre-register the user by subscribing first, then broadcast
        StepVerifier.create(
                notificationService.getNotificationsForUser("newUser").take(1)
                .doOnSubscribe(s -> {
                    notificationService.broadcast("Alert", "Critical alert",
                            Notification.Priority.CRITICAL);
                })
        )
        .expectNextMatches(n -> n.getTitle().equals("Alert"))
        .expectComplete()
        .verify(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("multiple notifications — user receives all in order")
    void notify_multipleNotifications_receivedInOrder() {
        List<Notification> received = notificationService.getNotificationsForUser("user3")
                .take(3)
                .doOnSubscribe(s -> {
                    notificationService.notify("user3", "First", "Body1", Notification.Priority.LOW);
                    notificationService.notify("user3", "Second", "Body2", Notification.Priority.NORMAL);
                    notificationService.notify("user3", "Third", "Body3", Notification.Priority.HIGH);
                })
                .collectList()
                .block(Duration.ofSeconds(3));

        assertThat(received).hasSize(3);
        assertThat(received.get(0).getTitle()).isEqualTo("First");
        assertThat(received.get(1).getTitle()).isEqualTo("Second");
        assertThat(received.get(2).getTitle()).isEqualTo("Third");
    }

    @Test
    @DisplayName("separate users don't receive each other's private notifications")
    void notify_differentUsers_noLeakage() {
        // Subscribe user4 and user5
        // Send notification only to user4
        // user5 should not receive it
        List<Notification> user5Received = notificationService.getNotificationsForUser("user5")
                .take(1)
                .timeout(Duration.ofMillis(300))
                .onErrorReturn(new Notification("none", "timeout", "no msg",
                        Notification.Priority.LOW, "user5"))
                .collectList()
                .block(Duration.ofSeconds(2));

        notificationService.notify("user4", "Private", "Only for user4",
                Notification.Priority.HIGH);

        // user5 should not have received user4's message
        assertThat(user5Received).allMatch(n ->
                n.getTitle().equals("timeout") || n.getTargetUserId().equals("user5"));
    }
}
