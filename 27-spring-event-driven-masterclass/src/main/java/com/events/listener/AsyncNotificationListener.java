package com.events.listener;

import com.events.event.OrderCreatedEvent;
import com.events.event.OrderShippedEvent;
import com.events.event.UserRegisteredEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * AsyncNotificationListener — demonstrates {@code @Async} event listeners.
 *
 * By annotating the handler with @Async (and specifying our custom
 * "eventTaskExecutor"), the listener runs in a SEPARATE THREAD from the
 * publisher. The publisher does NOT wait for these to complete.
 *
 * Use cases:
 * - Push notifications (Firebase, APNs)
 * - SMS sending (Twilio)
 * - Webhooks to external partners
 * - Long-running post-processing (PDF generation, video encoding)
 *
 * Important: because the listener runs in a different thread after the
 * publishing thread has already returned, it runs OUTSIDE the original
 * transaction. If the publisher rolled back, this listener may still execute
 * (combine with @TransactionalEventListener if you need AFTER_COMMIT guarantee).
 */
@Component
public class AsyncNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(AsyncNotificationListener.class);

    /**
     * Push notification when an order is created.
     * Runs on the "eventTaskExecutor" thread pool — non-blocking for the caller.
     */
    @Async("eventTaskExecutor")
    @EventListener
    public void onOrderCreatedAsync(OrderCreatedEvent event) throws InterruptedException {
        log.info("[ASYNC] [{}] Sending push notification for order #{}",
                Thread.currentThread().getName(), event.getOrder().getId());
        // Simulate latency (e.g. external push notification service call)
        Thread.sleep(10);
        log.info("[ASYNC] Push notification sent for order #{}", event.getOrder().getId());
    }

    /**
     * SMS notification when an order is shipped.
     * Runs asynchronously — does not block the shipping workflow.
     */
    @Async("eventTaskExecutor")
    @EventListener
    public void onOrderShippedAsync(OrderShippedEvent event) throws InterruptedException {
        log.info("[ASYNC] [{}] Sending SMS for shipment of order #{}",
                Thread.currentThread().getName(), event.getOrder().getId());
        Thread.sleep(10);
        log.info("[ASYNC] SMS sent for order #{} tracking={}", event.getOrder().getId(),
                event.getTrackingNumber());
    }

    /**
     * Welcome push notification for new users.
     */
    @Async("eventTaskExecutor")
    @EventListener
    public void onUserRegisteredAsync(UserRegisteredEvent event) throws InterruptedException {
        log.info("[ASYNC] [{}] Sending welcome push to user #{}",
                Thread.currentThread().getName(), event.getUserId());
        Thread.sleep(10);
        log.info("[ASYNC] Welcome push sent to {}", event.getEmail());
    }
}
