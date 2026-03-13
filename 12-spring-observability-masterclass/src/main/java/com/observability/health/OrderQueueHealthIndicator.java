package com.observability.health;

import com.observability.repository.OrderRepository;
import com.observability.entity.Order;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Custom HealthIndicator.
 *
 * Demonstrates implementing a custom /actuator/health contributor:
 * - Reports DOWN if there are too many stuck PROCESSING orders
 * - Reports DEGRADED (OUT_OF_SERVICE) if PENDING queue is very large
 * - Reports UP with useful stats otherwise
 *
 * Visible at: GET /actuator/health/orderQueue
 */
@Component("orderQueue")
public class OrderQueueHealthIndicator implements HealthIndicator {

    private static final long MAX_STUCK_PROCESSING = 100;
    private static final long DEGRADED_PENDING_THRESHOLD = 500;

    private final OrderRepository orderRepository;

    public OrderQueueHealthIndicator(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public Health health() {
        long pendingCount    = orderRepository.countByStatus(Order.Status.PENDING);
        long processingCount = orderRepository.countByStatus(Order.Status.PROCESSING);
        long completedCount  = orderRepository.countByStatus(Order.Status.COMPLETED);

        if (processingCount > MAX_STUCK_PROCESSING) {
            return Health.down()
                    .withDetail("reason", "Too many stuck PROCESSING orders")
                    .withDetail("processing", processingCount)
                    .withDetail("threshold", MAX_STUCK_PROCESSING)
                    .build();
        }

        if (pendingCount > DEGRADED_PENDING_THRESHOLD) {
            return Health.outOfService()
                    .withDetail("reason", "PENDING queue is very large")
                    .withDetail("pending", pendingCount)
                    .withDetail("threshold", DEGRADED_PENDING_THRESHOLD)
                    .build();
        }

        return Health.up()
                .withDetail("pending", pendingCount)
                .withDetail("processing", processingCount)
                .withDetail("completed", completedCount)
                .build();
    }
}
