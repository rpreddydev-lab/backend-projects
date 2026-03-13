package com.ratelimiting.service;

import com.ratelimiting.config.RateLimitProperties;
import com.ratelimiting.model.Plan;
import com.ratelimiting.model.RateLimitResult;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

/**
 * Facade that routes rate-limit checks to the correct algorithm and key strategy,
 * and records Micrometer metrics for allowed vs throttled requests.
 */
@Service
public class RateLimitService {

    private final TokenBucketRateLimiter         tokenBucketLimiter;
    private final RateLimitProperties            properties;
    private final MeterRegistry                  meterRegistry;

    // Optional Redis limiter — may be null when Redis is excluded
    private final SlidingWindowRedisRateLimiter  redisLimiter;

    private final Counter allowedCounter;
    private final Counter throttledCounter;

    public RateLimitService(TokenBucketRateLimiter tokenBucketLimiter,
                             RateLimitProperties properties,
                             MeterRegistry meterRegistry,
                             // Optional: null when Redis is not available
                             @org.springframework.beans.factory.annotation.Autowired(required = false)
                             SlidingWindowRedisRateLimiter redisLimiter) {
        this.tokenBucketLimiter = tokenBucketLimiter;
        this.properties         = properties;
        this.meterRegistry      = meterRegistry;
        this.redisLimiter       = redisLimiter;
        this.allowedCounter     = Counter.builder("rate_limit_allowed_total")
                .description("Total allowed requests").register(meterRegistry);
        this.throttledCounter   = Counter.builder("rate_limit_throttled_total")
                .description("Total throttled requests").register(meterRegistry);
    }

    // -----------------------------------------------------------------------
    // By IP address
    // -----------------------------------------------------------------------

    public RateLimitResult checkByIp(String ip) {
        String key   = "ip:" + ip;
        RateLimitResult result = tokenBucketLimiter.tryConsume(
                key, properties.getDefaultLimit(), properties.getWindowSeconds());
        record(result);
        return result;
    }

    // -----------------------------------------------------------------------
    // By API key (with per-key limit overrides)
    // -----------------------------------------------------------------------

    public RateLimitResult checkByApiKey(String apiKey) {
        int limit  = properties.getApiKeyLimits().getOrDefault(apiKey, properties.getDefaultLimit());
        String key = "apikey:" + apiKey;
        RateLimitResult result;
        if (redisLimiter != null) {
            result = redisLimiter.tryConsume(key, limit, properties.getWindowSeconds());
        } else {
            result = tokenBucketLimiter.tryConsume(key, limit, properties.getWindowSeconds());
        }
        record(result);
        return result;
    }

    // -----------------------------------------------------------------------
    // By subscription plan
    // -----------------------------------------------------------------------

    public RateLimitResult checkByPlan(String userId, Plan plan) {
        String key   = "plan:" + plan.name() + ":" + userId;
        RateLimitResult result = tokenBucketLimiter.tryConsume(
                key, plan.getRequestsPerWindow(), plan.getWindowSeconds());
        record(result);
        return result;
    }

    // -----------------------------------------------------------------------
    // Generic (used by the interceptor, key already resolved)
    // -----------------------------------------------------------------------

    public RateLimitResult check(String key, long limit, int windowSeconds) {
        RateLimitResult result = tokenBucketLimiter.tryConsume(key, limit, windowSeconds);
        record(result);
        return result;
    }

    /** Returns the configured per-key limit, or the default limit. */
    public int resolveApiKeyLimit(String apiKey) {
        return properties.getApiKeyLimits().getOrDefault(apiKey, properties.getDefaultLimit());
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private void record(RateLimitResult result) {
        if (result.isAllowed()) {
            allowedCounter.increment();
        } else {
            throttledCounter.increment();
        }
    }
}
