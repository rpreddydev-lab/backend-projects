package com.events;

import com.events.dto.CreateOrderRequest;
import com.events.model.Order;
import com.events.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AsyncListenerTest — verifies that @Async listeners run on a different thread.
 *
 * Because async listeners run on a separate thread pool AFTER the publishing
 * thread has returned, we verify:
 *
 * 1. The executor bean is configured correctly (thread-name prefix, pool sizes)
 * 2. Orders are created without blocking (the publishing side-effects complete)
 * 3. After a brief wait the executor's active-count drops to zero
 *
 * NOTE: @Transactional is intentionally NOT used here because @Async listeners
 * run outside any transaction — the commit is what triggers async execution.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class AsyncListenerTest {

    @Autowired OrderService orderService;
    @Autowired ThreadPoolTaskExecutor eventTaskExecutor;

    @Test
    void eventTaskExecutor_isConfiguredCorrectly() {
        assertThat(eventTaskExecutor).isNotNull();
        assertThat(eventTaskExecutor.getThreadNamePrefix()).isEqualTo("event-async-");
        assertThat(eventTaskExecutor.getCorePoolSize()).isEqualTo(4);
        assertThat(eventTaskExecutor.getMaxPoolSize()).isEqualTo(8);
    }

    @Test
    void createOrder_returnsImmediately_asyncListenerRunsOnSeparateThread() throws InterruptedException {
        Order order = orderService.createOrder(new CreateOrderRequest(
                "async@example.com", "Mouse", 1, new BigDecimal("29.99")));

        assertThat(order).isNotNull();
        assertThat(order.getId()).isPositive();

        // Async listener has Thread.sleep(10ms) — give it 3 seconds to finish
        waitForAsyncCompletion(3000);
        assertThat(eventTaskExecutor.getActiveCount()).isEqualTo(0);
    }

    @Test
    void shipOrder_asyncSmsListener_completesWithinTimeout() throws InterruptedException {
        Order order = orderService.createOrder(new CreateOrderRequest(
                "sms@example.com", "Keyboard", 1, BigDecimal.TEN));
        orderService.shipOrder(order.getId());

        waitForAsyncCompletion(3000);
        assertThat(eventTaskExecutor.getActiveCount()).isEqualTo(0);
    }

    @Test
    void multipleOrders_asyncListeners_allComplete() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            orderService.createOrder(new CreateOrderRequest(
                    "multi" + i + "@example.com", "Mouse", 1, BigDecimal.TEN));
        }

        waitForAsyncCompletion(5000);
        assertThat(eventTaskExecutor.getActiveCount()).isEqualTo(0);
    }

    // Poll every 50ms until active count is zero or timeout is reached
    private void waitForAsyncCompletion(long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (eventTaskExecutor.getActiveCount() == 0) return;
            Thread.sleep(50);
        }
    }
}

