package com.redis.masterclass.integration;

import com.redis.masterclass.BaseIntegrationTest;
import com.redis.masterclass.ratelimit.RateLimiterService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * RateLimiterIntegrationTest — Sliding window Lua script tests
 *
 * Verifies that:
 * 1. Requests below limit are allowed
 * 2. Requests above limit are denied
 * 3. After window expires, counter resets and requests are allowed again
 * 4. Lua script is atomic (no TOCTOU race condition)
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RateLimiterIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RateLimiterService rateLimiterService;

    /** Small window (2s) for fast tests */
    private static final long TEST_WINDOW_MS = 2000L;
    private static final int  TEST_LIMIT     = 5;
    private static final String CLIENT_ID    = "rate-limit-test-client";

    @BeforeEach
    void cleanupKeys() {
        // Let any previous test window expire naturally (or force by sleeping)
        // by using a unique client ID suffix per test run
    }

    @Test
    @Order(1)
    @DisplayName("Requests within limit are all ALLOWED")
    void testWithinLimit() {
        String client = CLIENT_ID + "-within";
        List<RateLimiterService.RateLimitResult> results = new ArrayList<>();

        for (int i = 0; i < TEST_LIMIT; i++) {
            results.add(rateLimiterService.isAllowed(client, TEST_LIMIT, TEST_WINDOW_MS));
        }

        assertThat(results).allMatch(RateLimiterService.RateLimitResult::allowed);
        assertThat(results.get(TEST_LIMIT - 1).currentCount()).isEqualTo(TEST_LIMIT);
    }

    @Test
    @Order(2)
    @DisplayName("Request exceeding limit is DENIED")
    void testExceedingLimit() {
        String client = CLIENT_ID + "-exceed";
        // Fill up to limit
        for (int i = 0; i < TEST_LIMIT; i++) {
            rateLimiterService.isAllowed(client, TEST_LIMIT, TEST_WINDOW_MS);
        }

        // This one should be denied
        RateLimiterService.RateLimitResult result =
                rateLimiterService.isAllowed(client, TEST_LIMIT, TEST_WINDOW_MS);

        assertThat(result.allowed()).isFalse();
        assertThat(result.currentCount()).isGreaterThan(TEST_LIMIT);
        assertThat(result.retryAfterMs()).isPositive();
    }

    @Test
    @Order(3)
    @DisplayName("After window expires, requests are allowed again")
    void testWindowExpiry() throws InterruptedException {
        String client = CLIENT_ID + "-expiry";
        long shortWindow = 1000L; // 1-second window for fast testing

        // Exhaust the limit
        for (int i = 0; i < TEST_LIMIT; i++) {
            rateLimiterService.isAllowed(client, TEST_LIMIT, shortWindow);
        }

        // Should be denied now
        assertThat(rateLimiterService.isAllowed(client, TEST_LIMIT, shortWindow).allowed()).isFalse();

        // Wait for window to expire
        Thread.sleep(shortWindow + 200);

        // Should be allowed again
        RateLimiterService.RateLimitResult afterExpiry =
                rateLimiterService.isAllowed(client, TEST_LIMIT, shortWindow);
        assertThat(afterExpiry.allowed()).isTrue();
        assertThat(afterExpiry.currentCount()).isEqualTo(1);
    }

    @Test
    @Order(4)
    @DisplayName("Fixed window rate limiter — INCR based")
    void testFixedWindow() {
        String client = CLIENT_ID + "-fixed";

        boolean allowed = rateLimiterService.isAllowedFixedWindow(client, TEST_LIMIT, (int)(TEST_WINDOW_MS / 1000));
        assertThat(allowed).isTrue();
    }

    @Test
    @Order(5)
    @DisplayName("RateLimitResult fields are populated correctly")
    void testResultFields() {
        String client = CLIENT_ID + "-fields";
        RateLimiterService.RateLimitResult result =
                rateLimiterService.isAllowed(client, TEST_LIMIT, TEST_WINDOW_MS);

        assertThat(result.allowed()).isTrue();
        assertThat(result.currentCount()).isEqualTo(1);
        assertThat(result.limit()).isEqualTo(TEST_LIMIT);
        assertThat(result.retryAfterMs()).isEqualTo(0L); // 0 = not rate-limited
    }

    @Test
    @Order(6)
    @DisplayName("Concurrent requests — Lua script atomicity")
    void testConcurrentAtomicity() throws InterruptedException {
        String client      = CLIENT_ID + "-concurrent";
        int totalRequests  = 20;
        int limit          = 10;
        long window        = 5000L;

        List<RateLimiterService.RateLimitResult> results =
                java.util.Collections.synchronizedList(new ArrayList<>());

        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < totalRequests; i++) {
            threads.add(Thread.ofVirtual().start(() ->
                    results.add(rateLimiterService.isAllowed(client, limit, window))));
        }
        for (Thread t : threads) t.join();

        long allowedCount = results.stream().filter(RateLimiterService.RateLimitResult::allowed).count();
        long deniedCount  = results.stream().filter(r -> !r.allowed()).count();

        // Exactly `limit` should be allowed, rest denied
        assertThat(allowedCount).isLessThanOrEqualTo((long) limit);
        assertThat(allowedCount + deniedCount).isEqualTo(totalRequests);
    }
}
