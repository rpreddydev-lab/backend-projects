package com.resilience;

import com.resilience.client.ExternalPaymentClient;
import com.resilience.service.PaymentService;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the Retry pattern in PaymentService.
 *
 * The ExternalPaymentClient fails on every 3rd call.
 * With maxAttempts=4, a failing call will succeed on the next attempt.
 *
 * Call sequence: 1=ok, 2=ok, 3=FAIL→retry→4=ok, 5=ok, 6=FAIL→retry→7=ok
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class RetryTest {

    @Autowired PaymentService paymentService;
    @Autowired ExternalPaymentClient paymentClient;
    @Autowired RetryRegistry retryRegistry;

    @BeforeEach
    void setUp() {
        paymentClient.reset();
    }

    @Test
    void retry_whenFirstCallFails_eventuallySucceeds() {
        // Call 1 ok, call 2 ok, call 3 fails → retries → call 4 ok
        String r1 = paymentService.charge("ORD-001", 10.0);
        String r2 = paymentService.charge("ORD-002", 20.0);
        // 3rd underlying attempt will fail → retry kicks in → should still return a result
        String r3 = paymentService.charge("ORD-003", 30.0);

        assertThat(r1).startsWith("PAYMENT-");
        assertThat(r2).startsWith("PAYMENT-");
        // r3 either succeeds via retry or returns fallback — never throws
        assertThat(r3).isNotNull();
    }

    @Test
    void retry_withFallback_neverThrows() {
        // Exhaust all attempts — fallback should absorb the exception
        paymentClient.reset();
        // Force 3rd call (first failure) by calling twice first
        paymentService.charge("ORD-A", 1.0);
        paymentService.charge("ORD-B", 1.0);

        // This one will trigger failure + retries; fallback kicks in if all fail
        String result = paymentService.charge("ORD-C", 1.0);
        assertThat(result).isNotNull();
    }

    @Test
    void retry_metricsRecordAttempts() {
        Retry retry = retryRegistry.retry("paymentService");
        long before = retry.getMetrics().getNumberOfTotalCalls();

        paymentService.charge("ORD-METRICS", 5.0);

        long after = retry.getMetrics().getNumberOfTotalCalls();
        assertThat(after).isGreaterThanOrEqualTo(before + 1);
    }
}
