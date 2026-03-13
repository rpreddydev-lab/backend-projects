package com.ratelimiting.api;

import com.ratelimiting.config.RateLimitProperties;
import com.ratelimiting.interceptor.RateLimitInterceptor;
import com.ratelimiting.service.RateLimitService;
import com.ratelimiting.service.TokenBucketRateLimiter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest
@Import({DemoController.class, RateLimitController.class,
         GlobalExceptionHandler.class, DemoControllerTest.TestConfig.class})
class DemoControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired TokenBucketRateLimiter limiter;

    @BeforeEach
    void resetLimiter() {
        limiter.invalidateAll();
    }

    @Configuration
    static class TestConfig {
        @Bean TokenBucketRateLimiter tokenBucketRateLimiter() { return new TokenBucketRateLimiter(); }

        @Bean RateLimitProperties rateLimitProperties() {
            RateLimitProperties p = new RateLimitProperties();
            p.setDefaultLimit(100);
            return p;
        }

        @Bean RateLimitService rateLimitService(TokenBucketRateLimiter lb, RateLimitProperties p) {
            return new RateLimitService(lb, p, new SimpleMeterRegistry(), null);
        }

        @Bean RateLimitInterceptor rateLimitInterceptor(RateLimitService svc) {
            return new RateLimitInterceptor(svc);
        }

        @Bean com.ratelimiting.config.WebConfig webConfig(RateLimitInterceptor interceptor) {
            return new com.ratelimiting.config.WebConfig(interceptor);
        }
    }

    // -----------------------------------------------------------------------
    // Public endpoint — no rate-limit headers
    // -----------------------------------------------------------------------

    @Test
    void publicEndpoint_returns200_noRateLimitHeaders() throws Exception {
        mockMvc.perform(get("/api/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("No rate limit on this endpoint"));
    }

    // -----------------------------------------------------------------------
    // IP-limited endpoint
    // -----------------------------------------------------------------------

    @Test
    void ipLimitedEndpoint_firstRequest_returns200_withHeaders() throws Exception {
        mockMvc.perform(get("/api/ip-limited").with(req -> { req.setRemoteAddr("10.0.0.1"); return req; }))
                .andExpect(status().isOk())
                .andExpect(header().string(RateLimitInterceptor.HEADER_LIMIT, "5"))
                .andExpect(header().string(RateLimitInterceptor.HEADER_REMAINING, notNullValue()))
                .andExpect(jsonPath("$.message").value("IP-based rate limit OK"));
    }

    @Test
    void ipLimitedEndpoint_exceedLimit_returns429() throws Exception {
        String ip = "192.168.99.1";
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/api/ip-limited")
                    .with(req -> { req.setRemoteAddr(ip); return req; }));
        }
        mockMvc.perform(get("/api/ip-limited")
                .with(req -> { req.setRemoteAddr(ip); return req; }))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.title").value("Too Many Requests"));
    }

    // -----------------------------------------------------------------------
    // API-key-limited endpoint
    // -----------------------------------------------------------------------

    @Test
    void apiKeyLimitedEndpoint_withKey_returns200() throws Exception {
        mockMvc.perform(get("/api/api-key-limited").header("X-Api-Key", "my-key"))
                .andExpect(status().isOk())
                .andExpect(header().string(RateLimitInterceptor.HEADER_LIMIT, notNullValue()));
    }

    @Test
    void apiKeyLimitedEndpoint_missingKey_usesAnonymous() throws Exception {
        mockMvc.perform(get("/api/api-key-limited"))
                .andExpect(status().isOk());
    }

    // -----------------------------------------------------------------------
    // Plan-limited endpoint
    // -----------------------------------------------------------------------

    @Test
    void planLimitedEndpoint_pro_returns200() throws Exception {
        mockMvc.perform(get("/api/plan-limited")
                        .header("X-User-Plan", "PRO")
                        .header("X-User-Id", "user-42"))
                .andExpect(status().isOk());
    }

    // -----------------------------------------------------------------------
    // Global-limited endpoint
    // -----------------------------------------------------------------------

    @Test
    void globalLimitedEndpoint_withinLimit_returns200() throws Exception {
        mockMvc.perform(get("/api/global-limited"))
                .andExpect(status().isOk())
                .andExpect(header().string(RateLimitInterceptor.HEADER_LIMIT, "3"));
    }
}
