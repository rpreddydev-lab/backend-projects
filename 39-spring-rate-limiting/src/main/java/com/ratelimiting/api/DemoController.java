package com.ratelimiting.api;

import com.ratelimiting.annotation.RateLimited;
import com.ratelimiting.annotation.RateLimited.KeyStrategy;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Demo controller showing the different rate-limit strategies.
 */
@RestController
@RequestMapping("/api")
public class DemoController {

    /** Limited by client IP: 5 requests per 10 seconds. */
    @GetMapping("/ip-limited")
    @RateLimited(limit = 5, windowSeconds = 10, keyStrategy = KeyStrategy.IP)
    public Map<String, Object> ipLimited() {
        return Map.of("message", "IP-based rate limit OK", "timestamp", Instant.now());
    }

    /** Limited by X-Api-Key header. */
    @GetMapping("/api-key-limited")
    @RateLimited(limit = 10, windowSeconds = 60, keyStrategy = KeyStrategy.API_KEY)
    public Map<String, Object> apiKeyLimited() {
        return Map.of("message", "API-key rate limit OK", "timestamp", Instant.now());
    }

    /** Limited per subscription plan (X-User-Plan header). */
    @GetMapping("/plan-limited")
    @RateLimited(keyStrategy = KeyStrategy.PLAN)
    public Map<String, Object> planLimited() {
        return Map.of("message", "Plan-based rate limit OK", "timestamp", Instant.now());
    }

    /** Global limit: 3 requests per 5 seconds shared by all callers. */
    @GetMapping("/global-limited")
    @RateLimited(limit = 3, windowSeconds = 5, keyStrategy = KeyStrategy.GLOBAL)
    public Map<String, Object> globalLimited() {
        return Map.of("message", "Global rate limit OK", "timestamp", Instant.now());
    }

    /** Unrestricted endpoint — no rate limit annotation. */
    @GetMapping("/public")
    public Map<String, Object> publicEndpoint() {
        return Map.of("message", "No rate limit on this endpoint", "timestamp", Instant.now());
    }
}
