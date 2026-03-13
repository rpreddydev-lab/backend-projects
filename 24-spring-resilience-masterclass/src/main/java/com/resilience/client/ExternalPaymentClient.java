package com.resilience.client;

import com.resilience.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simulates an unstable external payment service.
 *
 * Behaviour:
 *  - Every 3rd call → throws ExternalServiceException  (circuit breaker triggers)
 *  - Every 5th call → sleeps 3 seconds                 (time limiter triggers)
 *  - Otherwise      → succeeds normally
 *
 * This makes it easy to demo CircuitBreaker, Retry, RateLimiter, Bulkhead, TimeLimiter.
 */
@Component
public class ExternalPaymentClient {

    private static final Logger log = LoggerFactory.getLogger(ExternalPaymentClient.class);
    private final AtomicInteger callCount = new AtomicInteger(0);
    private final Random random = new Random();

    public String charge(String orderId, double amount) {
        int count = callCount.incrementAndGet();
        log.info("ExternalPaymentClient.charge() called — attempt #{}", count);

        // Every 3rd call fails
        if (count % 3 == 0) {
            log.warn("Simulating payment service failure on call #{}", count);
            throw new ExternalServiceException("Payment gateway timeout on attempt #" + count);
        }

        // Every 5th call is very slow
        if (count % 5 == 0) {
            log.warn("Simulating slow payment service on call #{}", count);
            try {
                Thread.sleep(3_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        return "PAYMENT-" + orderId.toUpperCase() + "-" + count;
    }

    public String checkInventory(String productId) {
        if (random.nextInt(4) == 0) {   // 25% chance of failure
            throw new ExternalServiceException("Inventory service unavailable");
        }
        return "INVENTORY-OK-" + productId;
    }

    public String generateReport(String reportType) throws InterruptedException {
        // Always slow — designed to trigger TimeLimiter
        Thread.sleep(2_500);
        return "REPORT-" + reportType.toUpperCase() + "-GENERATED";
    }

    /** Reset call counter — useful in tests */
    public void reset() {
        callCount.set(0);
    }
}
