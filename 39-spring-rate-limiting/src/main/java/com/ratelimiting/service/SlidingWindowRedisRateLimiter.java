package com.ratelimiting.service;

import com.ratelimiting.model.RateLimitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Distributed <b>Sliding Window Counter</b> rate limiter backed by Redis.
 *
 * <p>Uses a Lua script executed atomically on Redis to count requests within
 * the rolling window.  Falls back to {@link TokenBucketRateLimiter} when Redis
 * is unavailable.
 */
@Service
@ConditionalOnBean(StringRedisTemplate.class)
public class SlidingWindowRedisRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(SlidingWindowRedisRateLimiter.class);

    /**
     * Lua script:
     * KEYS[1] = sorted-set key
     * ARGV[1] = current timestamp (millis)
     * ARGV[2] = window start (millis) = now - windowMs
     * ARGV[3] = limit
     * ARGV[4] = window TTL seconds
     *
     * Returns {count_in_window, 1_if_allowed}
     */
    private static final String SLIDING_WINDOW_SCRIPT = """
            local key      = KEYS[1]
            local now      = tonumber(ARGV[1])
            local windowStart = tonumber(ARGV[2])
            local limit    = tonumber(ARGV[3])
            local ttl      = tonumber(ARGV[4])
            redis.call('ZREMRANGEBYSCORE', key, '-inf', windowStart)
            local count = redis.call('ZCARD', key)
            if count < limit then
                redis.call('ZADD', key, now, now .. '-' .. math.random(100000))
                redis.call('EXPIRE', key, ttl)
                return {count + 1, 1}
            else
                redis.call('EXPIRE', key, ttl)
                return {count, 0}
            end
            """;

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<List<Long>> script;
    private final TokenBucketRateLimiter fallback;

    public SlidingWindowRedisRateLimiter(StringRedisTemplate redisTemplate,
                                          TokenBucketRateLimiter fallback) {
        this.redisTemplate = redisTemplate;
        this.fallback = fallback;
        this.script = new DefaultRedisScript<>();
        this.script.setScriptText(SLIDING_WINDOW_SCRIPT);
        this.script.setResultType((Class<List<Long>>) (Class<?>) List.class);
    }

    /**
     * Try to allow the request for the given key within the sliding window.
     *
     * @param key           rate-limit key (e.g. "ip:192.168.1.1")
     * @param limit         max requests per window
     * @param windowSeconds window size in seconds
     */
    public RateLimitResult tryConsume(String key, long limit, int windowSeconds) {
        try {
            long nowMs        = Instant.now().toEpochMilli();
            long windowStartMs = nowMs - (windowSeconds * 1000L);
            List<Long> result = redisTemplate.execute(
                    script,
                    List.of("ratelimit:" + key),
                    String.valueOf(nowMs),
                    String.valueOf(windowStartMs),
                    String.valueOf(limit),
                    String.valueOf(windowSeconds + 1));
            if (result == null || result.isEmpty()) {
                return fallback.tryConsume(key, limit, windowSeconds);
            }
            long count   = result.get(0);
            boolean allowed = result.get(1) == 1L;
            long remaining  = allowed ? limit - count : 0;
            return new RateLimitResult(allowed, remaining, limit, windowSeconds);
        } catch (Exception e) {
            log.warn("Redis unavailable for rate limiting (key={}), falling back to local limiter: {}", key, e.getMessage());
            return fallback.tryConsume(key, limit, windowSeconds);
        }
    }
}
