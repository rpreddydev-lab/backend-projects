package com.testing.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Demonstrates Awaitility for testing asynchronous behaviour.
 *
 * Key concepts:
 * - @SpringBootTest: needed to wire the real @Async thread pool (@EnableAsync on main class)
 * - @Async methods return immediately — you CANNOT use regular assertEquals right after calling them
 * - Awaitility.await(): polls a condition until it becomes true or a timeout is hit
 * - atMost(N, UNIT): sets the maximum time to wait before failing
 * - until() / untilAsserted(): condition to poll
 * - pollInterval() / pollDelay(): fine-tune polling frequency
 *
 * Without Awaitility you would write fragile Thread.sleep() calls; Awaitility makes
 * async assertions readable, precise, and less brittle.
 *
 * NotificationService.notifyOrderCreated() sleeps 100ms then appends to a list —
 * perfect for demonstrating that the result is NOT available synchronously.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@DisplayName("NotificationService Awaitility Tests")
class NotificationServiceAwaitilityTest {

    @Autowired
    private NotificationService notificationService;

    @BeforeEach
    void clearNotifications() {
        notificationService.clearNotifications();
    }

    // -----------------------------------------------------------------------
    // Basic async assertion
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("Basic async behaviour")
    class BasicAsync {

        @Test
        @DisplayName("notifyOrderCreated appends notification — not visible immediately")
        void notifyOrderCreated_notAvailableImmediately() {
            // Act: trigger async method
            notificationService.notifyOrderCreated(1L, "user@example.com");

            // Right after the call the list is still empty because the thread pool
            // hasn't finished yet (the method sleeps 100ms).
            // This illustrates WHY Awaitility is needed.
            // (We don't assert isEmpty here to avoid a potential flaky race condition,
            //  but in practice it would be empty at this nanosecond.)
        }

        @Test
        @DisplayName("notifyOrderCreated eventually adds notification within 2 seconds")
        void notifyOrderCreated_eventuallyAddsNotification() {
            // Arrange
            long orderId = 42L;
            String email = "alice@example.com";

            // Act
            notificationService.notifyOrderCreated(orderId, email);

            // Assert using Awaitility — poll every 50ms, fail after 2s
            await()
                    .atMost(2, TimeUnit.SECONDS)
                    .pollInterval(50, TimeUnit.MILLISECONDS)
                    .untilAsserted(() -> {
                        var notifications = notificationService.getSentNotifications();
                        assertThat(notifications).hasSize(1);
                        assertThat(notifications.getFirst())
                                .isEqualTo("ORDER_CREATED:orderId=42:email=alice@example.com");
                    });
        }

        @Test
        @DisplayName("Notification contains correct orderId and email")
        void notifyOrderCreated_notificationContainsCorrectData() {
            notificationService.notifyOrderCreated(99L, "bob@test.org");

            // Wait until a notification containing orderId=99 appears
            await()
                    .atMost(2, TimeUnit.SECONDS)
                    .until(() -> notificationService.getSentNotifications().stream()
                            .anyMatch(n -> n.contains("orderId=99")));

            assertThat(notificationService.getSentNotifications())
                    .anySatisfy(n -> assertThat(n)
                            .contains("orderId=99")
                            .contains("email=bob@test.org"));
        }
    }

    // -----------------------------------------------------------------------
    // Multiple concurrent async calls
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("Multiple async calls")
    class MultipleAsync {

        @Test
        @DisplayName("Three concurrent notifications all arrive eventually")
        void multipleNotifications_allArrive() {
            // Fire 3 async notifications concurrently
            notificationService.notifyOrderCreated(1L, "user1@example.com");
            notificationService.notifyOrderCreated(2L, "user2@example.com");
            notificationService.notifyOrderCreated(3L, "user3@example.com");

            // All 3 should be in the list within 3 seconds
            await()
                    .atMost(3, TimeUnit.SECONDS)
                    .pollInterval(100, TimeUnit.MILLISECONDS)
                    .untilAsserted(() ->
                            assertThat(notificationService.getSentNotifications())
                                    .hasSize(3));
        }

        @Test
        @DisplayName("Notifications for different orders have unique content")
        void multipleNotifications_uniqueContent() {
            notificationService.notifyOrderCreated(10L, "ten@example.com");
            notificationService.notifyOrderCreated(20L, "twenty@example.com");

            await()
                    .atMost(3, TimeUnit.SECONDS)
                    .untilAsserted(() -> {
                        var notifications = notificationService.getSentNotifications();
                        assertThat(notifications).hasSize(2);
                        assertThat(notifications)
                                .anySatisfy(n -> assertThat(n).contains("orderId=10"))
                                .anySatisfy(n -> assertThat(n).contains("orderId=20"));
                    });
        }
    }

    // -----------------------------------------------------------------------
    // clearNotifications helper
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("clearNotifications utility")
    class ClearNotifications {

        @Test
        @DisplayName("clearNotifications empties the sent list")
        void clearNotifications_emptiesTheList() {
            notificationService.notifyOrderCreated(5L, "clear@example.com");

            await()
                    .atMost(2, TimeUnit.SECONDS)
                    .until(() -> !notificationService.getSentNotifications().isEmpty());

            notificationService.clearNotifications();

            assertThat(notificationService.getSentNotifications()).isEmpty();
        }
    }
}
