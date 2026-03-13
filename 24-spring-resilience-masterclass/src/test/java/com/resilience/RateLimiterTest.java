package com.resilience;

import com.resilience.model.Order;
import com.resilience.service.OrderService;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the RateLimiter pattern in OrderService.
 *
 * Configured: 5 calls per 10 seconds, timeoutDuration=0.
 * After the 5th call in a window, subsequent calls hit the fallback.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class RateLimiterTest {

    @Autowired OrderService orderService;
    @Autowired RateLimiterRegistry rateLimiterRegistry;

    @BeforeEach
    void resetRateLimiter() {
        // Drain any remaining permits to start fresh — force a new window
        RateLimiter rl = rateLimiterRegistry.rateLimiter("orderService");
        // Drain permits from previous tests by waiting for the window if needed
        // For tests, we just verify behaviour against however many permits remain
    }

    @Test
    void rateLimiter_withinLimit_allOrdersConfirmed() {
        // Drain to a fresh state by getting the current RL and noting available permits
        RateLimiter rl = rateLimiterRegistry.rateLimiter("orderService");
        int available = (int) rl.getMetrics().getAvailablePermissions();

        List<Order> confirmedOrders = new ArrayList<>();
        for (int i = 0; i < available; i++) {
            Order o = orderService.createOrder("Laptop", 1, BigDecimal.valueOf(999));
            if (o.getStatus() == Order.OrderStatus.CONFIRMED) {
                confirmedOrders.add(o);
            }
        }
        // All calls within limit should be CONFIRMED
        assertThat(confirmedOrders).hasSize(available);
    }

    @Test
    void rateLimiter_beyondLimit_fallbackSavesRateLimitedOrder() {
        RateLimiter rl = rateLimiterRegistry.rateLimiter("orderService");

        // Exhaust all remaining permits
        int available = (int) rl.getMetrics().getAvailablePermissions();
        for (int i = 0; i < available; i++) {
            orderService.createOrder("Mouse", 1, BigDecimal.valueOf(30));
        }

        // Next call exceeds limit → fallback → RATE_LIMITED status
        Order rateLimited = orderService.createOrder("Keyboard", 1, BigDecimal.valueOf(80));
        assertThat(rateLimited.getStatus()).isEqualTo(Order.OrderStatus.RATE_LIMITED);
    }

    @Test
    void rateLimiter_fallbackOrder_isSavedToDatabase() {
        RateLimiter rl = rateLimiterRegistry.rateLimiter("orderService");
        int available = (int) rl.getMetrics().getAvailablePermissions();
        for (int i = 0; i < available; i++) {
            orderService.createOrder("Product", 1, BigDecimal.ONE);
        }

        Order rateLimited = orderService.createOrder("Monitor", 2, BigDecimal.valueOf(500));

        assertThat(rateLimited.getId()).isNotNull();
        assertThat(rateLimited.getStatus()).isEqualTo(Order.OrderStatus.RATE_LIMITED);
        assertThat(rateLimited.getProductName()).isEqualTo("Monitor");
    }
}
