package com.observability.metrics;

import com.observability.repository.OrderRepository;
import com.observability.entity.Order;
import io.micrometer.core.instrument.*;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Custom business metrics registered with Micrometer.
 *
 * Demonstrates:
 * - Counter: total orders created, cancelled
 * - Timer: order processing duration (measures how long processing takes)
 * - Gauge: live count of PENDING orders queried from DB
 * - DistributionSummary: order amounts distribution
 *
 * These metrics are exposed at /actuator/prometheus in Prometheus format
 * and can be scraped and visualized in Grafana.
 */
@Component
public class OrderMetrics {

    // Counter — increments each time an order is created
    private final Counter ordersCreatedCounter;

    // Counter — increments each time an order is cancelled
    private final Counter ordersCancelledCounter;

    // Timer — records duration of order processing
    private final Timer orderProcessingTimer;

    // DistributionSummary — records the monetary amount of each order
    private final DistributionSummary orderAmountSummary;

    // Gauge backing value — live PENDING order count
    private final AtomicLong pendingOrderCount = new AtomicLong(0);

    public OrderMetrics(MeterRegistry registry, OrderRepository orderRepository) {
        this.ordersCreatedCounter = Counter.builder("orders.created.total")
                .description("Total number of orders created")
                .tag("app", "observability-masterclass")
                .register(registry);

        this.ordersCancelledCounter = Counter.builder("orders.cancelled.total")
                .description("Total number of orders cancelled")
                .tag("app", "observability-masterclass")
                .register(registry);

        this.orderProcessingTimer = Timer.builder("orders.processing.duration")
                .description("Time taken to process an order")
                .tag("app", "observability-masterclass")
                .publishPercentiles(0.5, 0.95, 0.99) // p50, p95, p99 latency
                .register(registry);

        this.orderAmountSummary = DistributionSummary.builder("orders.amount")
                .description("Distribution of order amounts in USD")
                .baseUnit("dollars")
                .publishPercentiles(0.5, 0.95)
                .register(registry);

        // Gauge — pulls live PENDING count from DB on each scrape
        Gauge.builder("orders.pending.count", orderRepository,
                        repo -> repo.countByStatus(Order.Status.PENDING))
                .description("Current number of pending orders")
                .register(registry);

        Gauge.builder("orders.completed.revenue", orderRepository,
                        OrderRepository::sumCompletedAmount)
                .description("Total revenue from completed orders")
                .baseUnit("dollars")
                .register(registry);
    }

    public void recordOrderCreated(double amount) {
        ordersCreatedCounter.increment();
        orderAmountSummary.record(amount);
    }

    public void recordOrderCancelled() {
        ordersCancelledCounter.increment();
    }

    /**
     * Wraps a Runnable in a Timer — records how long the processing took.
     */
    public void recordProcessingTime(Runnable processing) {
        orderProcessingTimer.record(processing);
    }

    /**
     * Returns the Timer so callers can use try-with-resources for accurate timing.
     */
    public Timer.Sample startTimer() {
        return Timer.start();
    }

    public void stopTimer(Timer.Sample sample) {
        sample.stop(orderProcessingTimer);
    }
}
