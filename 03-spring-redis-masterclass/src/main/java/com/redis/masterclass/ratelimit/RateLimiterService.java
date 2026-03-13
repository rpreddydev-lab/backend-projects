package com.redis.masterclass.ratelimit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * RateLimiterService — Concept: Rate Limiting + Lua Scripting
 *
 * Two algorithms demonstrated:
 *
 * 1. Fixed Window Counter (simple):
 *    - Key: masterclass:ratelimit:<clientId>:<windowStart>
 *    - INCR the counter. If count > limit → reject.
 *    - EXPIRE the key at window end.
 *    - Downside: burst allowed at window boundary (last second of window + first second of next).
 *
 * 2. Sliding Window (Lua script, atomic):
 *    - Sorted set with timestamps as scores.
 *    - ZADD current timestamp, ZREMRANGEBYSCORE old entries, ZCARD = current count.
 *    - Fully atomic via Lua — no race condition between the check and the add.
 *    - Provides smooth rate limiting without boundary bursts.
 *
 * Why Lua?
 *   Lua scripts execute atomically on the Redis server. No other client
 *   can run commands between the ZADD and ZCARD — preventing the TOCTOU race
 *   that would exist if those were separate commands from the client.
 *
 *   Script is loaded once (EVALSHA reuses the compiled bytecode).
 *   SHA1 is computed once at startup; subsequent calls use the cached SHA.
 */
@Service
public class RateLimiterService {

    private static final Logger log = LoggerFactory.getLogger(RateLimiterService.class);

    /**
     * Sliding window Lua script:
     *   KEYS[1] = rate limit key (sorted set)
     *   ARGV[1] = current timestamp (ms)
     *   ARGV[2] = window size (ms)
     *   ARGV[3] = max requests per window
     *   ARGV[4] = TTL for the key (seconds)
     *
     * Returns: current request count (Long). If > limit, caller should reject.
     */
    private static final String SLIDING_WINDOW_LUA = """
            local key = KEYS[1]
            local now = tonumber(ARGV[1])
            local window = tonumber(ARGV[2])
            local limit = tonumber(ARGV[3])
            local ttl = tonumber(ARGV[4])
            -- Remove entries older than the window
            redis.call('ZREMRANGEBYSCORE', key, '-inf', now - window)
            -- Add current request with unique score (timestamp + random suffix)
            redis.call('ZADD', key, now, now .. '-' .. math.random(1, 1000000))
            -- Count entries in window
            local count = redis.call('ZCARD', key)
            -- Reset TTL
            redis.call('EXPIRE', key, ttl)
            return count
            """;

    private final StringRedisTemplate stringRedisTemplate;
    private final RedisScript<Long> slidingWindowScript;

    @Value("${app.ratelimit.requests-per-minute:10}")
    private int requestsPerMinute;

    @Value("${app.ratelimit.window-seconds:60}")
    private int windowSeconds;

    public RateLimiterService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.slidingWindowScript = new DefaultRedisScript<>(SLIDING_WINDOW_LUA, Long.class);
    }

    // ── Sliding Window (recommended) ─────────────────────────────────────────

    /**
     * Check and record a request using the sliding window algorithm.
     *
     * @param clientId  identifier (IP address, userId, API key)
     * @param limit     max requests per window
     * @param windowMs  window size in milliseconds
     * @return RateLimitResult with allowed flag and current count
     */
    public RateLimitResult isAllowed(String clientId, int limit, long windowMs) {
        String key = "masterclass:ratelimit:sliding:" + clientId;
        long now = System.currentTimeMillis();
        long ttl = (windowMs / 1000) + 1;

        Long count = stringRedisTemplate.execute(
                slidingWindowScript,
                List.of(key),
                String.valueOf(now),
                String.valueOf(windowMs),
                String.valueOf(limit),
                String.valueOf(ttl));

        long currentCount = count != null ? count : 0;
        boolean allowed = currentCount <= limit;

        log.debug("[RATE LIMIT] client={} count={}/{} allowed={}", clientId, currentCount, limit, allowed);
        return new RateLimitResult(allowed, currentCount, limit,
                allowed ? 0 : (windowMs - (now % windowMs)));
    }

    /**
     * Convenience overload using configured defaults.
     */
    public RateLimitResult isAllowed(String clientId) {
        return isAllowed(clientId, requestsPerMinute, windowSeconds * 1000L);
    }

    // ── Fixed Window Counter (simple alternative) ────────────────────────────

    /**
     * Fixed window rate limiter using INCR + EXPIRE.
     * Simpler than sliding window but allows boundary bursts.
     */
    public boolean isAllowedFixedWindow(String clientId, int limit, int windowSeconds) {
        String windowKey = String.valueOf(System.currentTimeMillis() / (windowSeconds * 1000L));
        String key = "masterclass:ratelimit:fixed:" + clientId + ":" + windowKey;

        Long count = stringRedisTemplate.opsForValue().increment(key);
        if (count != null && count == 1) {
            // First request in this window — set expiry
            stringRedisTemplate.expire(key, Duration.ofSeconds(windowSeconds));
        }

        return count != null && count <= limit;
    }

    // ── Result DTO ────────────────────────────────────────────────────────────

    public record RateLimitResult(boolean allowed, long currentCount,
                                   long limit, long retryAfterMs) {}
}
