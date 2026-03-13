package com.ratelimiting.service;

import com.ratelimiting.config.RateLimitProperties;
import com.ratelimiting.model.Plan;
import com.ratelimiting.model.RateLimitResult;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitServiceTest {

    private RateLimitService service;
    private TokenBucketRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new TokenBucketRateLimiter();
        RateLimitProperties props = new RateLimitProperties();
        props.setDefaultLimit(5);
        props.setWindowSeconds(60);
        props.getApiKeyLimits().put("premium-key", 100);
        service = new RateLimitService(limiter, props, new SimpleMeterRegistry(), null);
    }

    @Test
    void checkByIp_allowsWithinLimit() {
        RateLimitResult r = service.checkByIp("10.0.0.1");
        assertThat(r.isAllowed()).isTrue();
        assertThat(r.getLimit()).isEqualTo(5);
    }

    @Test
    void checkByApiKey_usesDefaultLimit_forUnknownKey() {
        RateLimitResult r = service.checkByApiKey("unknown-key");
        assertThat(r.isAllowed()).isTrue();
        assertThat(r.getLimit()).isEqualTo(5);
    }

    @Test
    void checkByApiKey_usesOverrideLimit_forKnownKey() {
        RateLimitResult r = service.checkByApiKey("premium-key");
        assertThat(r.isAllowed()).isTrue();
        assertThat(r.getLimit()).isEqualTo(100);
    }

    @Test
    void checkByPlan_free_has10Limit() {
        RateLimitResult r = service.checkByPlan("user1", Plan.FREE);
        assertThat(r.isAllowed()).isTrue();
        assertThat(r.getLimit()).isEqualTo(Plan.FREE.getRequestsPerWindow());
    }

    @Test
    void checkByPlan_enterprise_hasHighLimit() {
        RateLimitResult r = service.checkByPlan("user2", Plan.ENTERPRISE);
        assertThat(r.getLimit()).isEqualTo(Plan.ENTERPRISE.getRequestsPerWindow());
    }

    @Test
    void checkByIp_exhaustedLimit_isDenied() {
        String ip = "10.0.0.99";
        for (int i = 0; i < 5; i++) service.checkByIp(ip);
        RateLimitResult r = service.checkByIp(ip);
        assertThat(r.isAllowed()).isFalse();
    }

    @Test
    void metricsAreRecorded() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        RateLimitProperties props = new RateLimitProperties();
        props.setDefaultLimit(2);
        TokenBucketRateLimiter lb = new TokenBucketRateLimiter();
        RateLimitService svc = new RateLimitService(lb, props, registry, null);

        svc.checkByIp("1.2.3.4"); // allowed
        svc.checkByIp("1.2.3.4"); // allowed
        svc.checkByIp("1.2.3.4"); // throttled

        double allowed   = registry.counter("rate_limit_allowed_total").count();
        double throttled = registry.counter("rate_limit_throttled_total").count();
        assertThat(allowed).isEqualTo(2.0);
        assertThat(throttled).isEqualTo(1.0);
    }
}
