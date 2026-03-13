package com.ratelimiting.service;

import com.ratelimiting.model.RateLimitResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import org.junit.jupiter.api.Timeout;
import static org.assertj.core.api.Assertions.assertThat;

class TokenBucketRateLimiterTest {

    private TokenBucketRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new TokenBucketRateLimiter();
    }

    // -----------------------------------------------------------------------
    // Basic allow / deny
    // -----------------------------------------------------------------------

    @Test
    void firstRequest_isAllowed() {
        RateLimitResult result = limiter.tryConsume("user1", 5, 60);
        assertThat(result.isAllowed()).isTrue();
        assertThat(result.getLimit()).isEqualTo(5);
        assertThat(result.getRemaining()).isEqualTo(4);
    }

    @Test
    void requestsWithinLimit_areAllowed() {
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryConsume("user2", 5, 60).isAllowed()).isTrue();
        }
    }

    @Test
    void requestExceedingLimit_isDenied() {
        for (int i = 0; i < 5; i++) {
            limiter.tryConsume("user3", 5, 60);
        }
        RateLimitResult result = limiter.tryConsume("user3", 5, 60);
        assertThat(result.isAllowed()).isFalse();
        assertThat(result.getRemaining()).isZero();
    }

    @Test
    void differentKeys_trackSeparately() {
        // Exhaust key A
        for (int i = 0; i < 3; i++) limiter.tryConsume("keyA", 3, 60);
        assertThat(limiter.tryConsume("keyA", 3, 60).isAllowed()).isFalse();
        // Key B should still have full quota
        assertThat(limiter.tryConsume("keyB", 3, 60).isAllowed()).isTrue();
    }

    @Test
    void invalidate_resetsKey() {
        for (int i = 0; i < 5; i++) limiter.tryConsume("user4", 5, 60);
        assertThat(limiter.tryConsume("user4", 5, 60).isAllowed()).isFalse();
        limiter.invalidate("user4");
        assertThat(limiter.tryConsume("user4", 5, 60).isAllowed()).isTrue();
    }

    @Test
    void result_returnsCorrectLimitAndReset() {
        RateLimitResult r = limiter.tryConsume("user5", 10, 30);
        assertThat(r.getLimit()).isEqualTo(10);
        assertThat(r.getResetAfterSeconds()).isPositive();
    }

    // -----------------------------------------------------------------------
    // Concurrent requests
    // -----------------------------------------------------------------------

    @Test
    @Timeout(10)
    void concurrentRequests_neverExceedLimit() throws Exception {
        int limit     = 10;
        int totalReqs = 30;
        String key    = "concurrent-user";
        limiter.invalidate(key);

        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < totalReqs; i++) {
            futures.add(pool.submit(() -> limiter.tryConsume(key, limit, 60).isAllowed()));
        }
        pool.shutdown();
        boolean terminated = pool.awaitTermination(5, TimeUnit.SECONDS);
        assertThat(terminated).isTrue();

        long allowed = futures.stream().map(f -> {
            try { return f.get(); } catch (Exception e) { return false; }
        }).filter(Boolean::booleanValue).count();

        // Never more than `limit` requests should be allowed
        assertThat(allowed).isLessThanOrEqualTo(limit).isGreaterThan(0);
    }
}
