package com.resilience.service;

import com.resilience.client.ExternalPaymentClient;
import com.resilience.exception.ExternalServiceException;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Demonstrates the Retry pattern.
 *
 * @Retry will re-invoke the method up to maxAttempts on ExternalServiceException.
 * Configured with exponential backoff + jitter to avoid thundering herd.
 *
 * Retry sequence (configured in application.yml):
 *   Attempt 1 → fail → wait 500ms
 *   Attempt 2 → fail → wait 1000ms (multiplier 2)
 *   Attempt 3 → fail → wait 2000ms
 *   Attempt 4 → fail → fallback invoked
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final String RETRY_NAME = "paymentService";

    private final ExternalPaymentClient paymentClient;

    public PaymentService(ExternalPaymentClient paymentClient) {
        this.paymentClient = paymentClient;
    }

    /**
     * Charges the customer — retried automatically on ExternalServiceException.
     */
    @Retry(name = RETRY_NAME, fallbackMethod = "chargeFallback")
    public String charge(String orderId, double amount) {
        log.info("Attempting payment charge for order '{}' amount={}", orderId, amount);
        return paymentClient.charge(orderId, amount);
    }

    /**
     * Fallback: all retry attempts exhausted.
     * Records failure and returns a "scheduled for retry" message.
     */
    public String chargeFallback(String orderId, double amount, Throwable ex) {
        log.error("All retry attempts exhausted for order '{}'. Cause: {}", orderId, ex.getMessage());
        return "RETRY_EXHAUSTED: order " + orderId + " queued for manual processing";
    }

    /**
     * Same as charge but WITHOUT a fallback — lets the exception propagate.
     * Useful to observe retry behaviour without swallowing the error.
     */
    @Retry(name = RETRY_NAME)
    public String chargeWithNoFallback(String orderId, double amount) {
        log.info("Attempting payment charge (no fallback) for order '{}' amount={}", orderId, amount);
        return paymentClient.charge(orderId, amount);
    }
}
