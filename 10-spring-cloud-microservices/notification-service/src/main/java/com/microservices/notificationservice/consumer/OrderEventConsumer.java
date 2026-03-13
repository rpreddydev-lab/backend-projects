package com.microservices.notificationservice.consumer;

import com.microservices.notificationservice.event.OrderEvent;
import com.microservices.notificationservice.service.NotificationService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;

import java.util.function.Consumer;

/**
 * Spring Cloud Stream consumer functions.
 *
 * <p><strong>Functional programming model:</strong>
 * Spring Cloud Stream 4.x discovers beans that implement
 * {@code java.util.function.Consumer<T>} (or {@code Function}, {@code Supplier})
 * and automatically binds them to the configured channels/topics.
 *
 * <p>The bean name determines the binding name:
 * <pre>
 *   Bean name: handleOrderEvent        → binding: handleOrderEvent-in-0
 *   Bean name: handleOrderCancelled    → binding: handleOrderCancelled-in-0
 * </pre>
 *
 * <p><strong>Distributed tracing:</strong>
 * The Kafka record headers contain {@code traceparent} / {@code b3} headers
 * propagated from order-service. Spring Cloud Stream + Micrometer automatically
 * extract them and create a child span, so the Zipkin UI shows the full
 * order-service → notification-service trace.
 *
 * <p><strong>Error handling:</strong>
 * If the consumer throws an exception, Spring Cloud Stream retries up to
 * {@code max-attempts} times (configured in application.yml), then routes
 * the message to the Dead Letter Topic ({@code order-events.DLT}).
 */
@Configuration
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);

    private final NotificationService notificationService;
    private final Counter processedCounter;
    private final Counter errorCounter;

    public OrderEventConsumer(NotificationService notificationService,
                              MeterRegistry meterRegistry) {
        this.notificationService = notificationService;
        this.processedCounter = Counter.builder("notifications.processed")
                .description("Order events processed by notification service")
                .register(meterRegistry);
        this.errorCounter = Counter.builder("notifications.errors")
                .description("Order events that failed processing")
                .register(meterRegistry);
    }

    /**
     * Main consumer — handles ALL order events.
     *
     * <p>Uses {@code Message<OrderEvent>} (instead of just {@code OrderEvent})
     * to access Kafka headers like {@code eventType}, {@code orderRef},
     * and tracing headers.
     */
    @Bean
    @Observed(name = "notification.process", contextualName = "handleOrderEvent")
    public Consumer<Message<OrderEvent>> handleOrderEvent() {
        return message -> {
            OrderEvent event = message.getPayload();

            log.info("Received {} event for order={}  customer={}",
                event.getEventType(), event.getOrderReference(), event.getCustomerId());

            try {
                switch (event.getEventType()) {
                    case ORDER_PLACED    -> notificationService.sendOrderPlacedEmail(event);
                    case ORDER_CONFIRMED -> notificationService.sendOrderConfirmedEmail(event);
                    case ORDER_SHIPPED   -> notificationService.sendOrderShippedEmail(event);
                    case ORDER_DELIVERED -> notificationService.sendOrderDeliveredEmail(event);
                    default -> log.debug("No notification template for event type: {}",
                                   event.getEventType());
                }
                processedCounter.increment();
            } catch (Exception e) {
                errorCounter.increment();
                log.error("Failed to process event {} for order={}: {}",
                    event.getEventType(), event.getOrderReference(), e.getMessage());
                // Re-throw so Stream retries, then routes to DLT after max-attempts
                throw new RuntimeException("Notification processing failed", e);
            }
        };
    }

    /**
     * Dedicated consumer for ORDER_CANCELLED events with a separate consumer group.
     *
     * <p>Demonstrates running two independent consumers on the same topic —
     * both groups receive every message, but they process it independently.
     */
    @Bean
    public Consumer<OrderEvent> handleOrderCancelled() {
        return event -> {
            if (event.getEventType() != OrderEvent.Type.ORDER_CANCELLED) {
                return; // This consumer only cares about cancellations
            }
            log.info("Processing ORDER_CANCELLED for order={}", event.getOrderReference());
            notificationService.sendOrderCancelledEmail(event);
            processedCounter.increment();
        };
    }
}
