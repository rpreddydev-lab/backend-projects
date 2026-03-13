package com.ratelimiting.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ratelimiting.model.RateLimitResult;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * In-process <b>Token Bucket</b> rate limiter backed by a Caffeine cache.
 *
 * <p>Each bucket is identified by a {@code key} (IP, API key, user id, …).
 * Tokens are replenished at {@code refillRatePerSecond} tokens/second.
 * If the bucket has at least 1 token the request is allowed and a token is
 * consumed; otherwise HTTP 429 should be returned.
 */
@Service
public class TokenBucketRateLimiter {

    /**
     * Holds per-key bucket state: [tokens, lastRefillNanos].
     */
    private final Cache<String, long[]> cache;

    public TokenBucketRateLimiter() {
        this.cache = Caffeine.newBuilder()
                .expireAfterAccess(Duration.ofMinutes(10))
                .maximumSize(10_000)
                .build();
    }

    /**
     * Try to consume one token for the given key.
     *
     * @param key             the rate-limit key
     * @param capacity        max tokens in the bucket
     * @param refillPerSecond tokens added per second
     * @return rate-limit result
     */
    public RateLimitResult tryConsume(String key, long capacity, double refillPerSecond) {
        long nowNanos = System.nanoTime();
        long[] state = cache.get(key, k -> new long[]{capacity, nowNanos});

        synchronized (state) {
            long lastNanos  = state[1];
            long tokens     = state[0];
            long elapsedNs  = nowNanos - lastNanos;
            long refilled   = (long) (elapsedNs * refillPerSecond / 1_000_000_000.0);
            tokens = Math.min(capacity, tokens + refilled);
            if (refilled > 0) {
                state[1] = nowNanos;
            }
            if (tokens >= 1) {
                state[0] = tokens - 1;
                long resetSecs = (long) Math.ceil((capacity - state[0]) / refillPerSecond);
                return new RateLimitResult(true, state[0], capacity, resetSecs);
            } else {
                state[0] = 0;
                long resetSecs = (long) Math.ceil(1.0 / refillPerSecond);
                return new RateLimitResult(false, 0, capacity, resetSecs);
            }
        }
    }

    /** Convenience overload using per-window semantics (windowSeconds window). */
    public RateLimitResult tryConsume(String key, long limit, int windowSeconds) {
        double rps = (double) limit / windowSeconds;
        return tryConsume(key, limit, rps);
    }

    /** Evict a key (useful for tests). */
    public void invalidate(String key) {
        cache.invalidate(key);
    }

    /** Evict all keys. */
    public void invalidateAll() {
        cache.invalidateAll();
    }
}
