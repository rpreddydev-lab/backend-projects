package com.redis.masterclass.controller;

import com.redis.masterclass.dto.ApiResponse;
import com.redis.masterclass.ratelimit.RateLimiterService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * RateLimitController — Sliding-window rate limiter demo
 *
 * Demonstrates Lua-based atomic sliding window rate limiting.
 *   GET /api/rate-limit/check?clientId=user123
 *   GET /api/rate-limit/test               — uses IP as clientId
 */
@RestController
@RequestMapping("/api/rate-limit")
public class RateLimitController {

    private final RateLimiterService rateLimiterService;

    public RateLimitController(RateLimiterService rateLimiterService) {
        this.rateLimiterService = rateLimiterService;
    }

    @GetMapping("/check")
    public ResponseEntity<ApiResponse<Map<String, Object>>> check(
            @RequestParam(defaultValue = "default-client") String clientId) {

        RateLimiterService.RateLimitResult result = rateLimiterService.isAllowed(clientId);

        Map<String, Object> body = Map.of(
                "clientId",     clientId,
                "allowed",      result.allowed(),
                "currentCount", result.currentCount(),
                "limit",        result.limit(),
                "retryAfterMs", result.retryAfterMs()
        );

        if (result.allowed()) {
            return ResponseEntity.ok(ApiResponse.ok("Request allowed", body));
        } else {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("Rate limit exceeded. Retry after: "
                            + result.retryAfterMs() + "ms"));
        }
    }

    @GetMapping("/check-custom")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkCustom(
            @RequestParam String clientId,
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(defaultValue = "60000") long windowMs) {

        RateLimiterService.RateLimitResult result =
                rateLimiterService.isAllowed(clientId, limit, windowMs);

        Map<String, Object> body = Map.of(
                "clientId",     clientId,
                "allowed",      result.allowed(),
                "currentCount", result.currentCount(),
                "limit",        result.limit(),
                "windowMs",     windowMs,
                "retryAfterMs", result.retryAfterMs()
        );

        if (result.allowed()) {
            return ResponseEntity.ok(ApiResponse.ok("Request allowed", body));
        } else {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("Rate limit exceeded"));
        }
    }

    /** Simulate a burst of requests from one client to trigger rate limiting */
    @GetMapping("/simulate-burst")
    public ResponseEntity<ApiResponse<Map<String, Object>>> simulateBurst(
            @RequestParam(defaultValue = "burst-client") String clientId,
            @RequestParam(defaultValue = "15") int requests) {
        int allowed = 0;
        int denied  = 0;
        for (int i = 0; i < requests; i++) {
            if (rateLimiterService.isAllowed(clientId).allowed()) allowed++;
            else denied++;
        }
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "clientId",        clientId,
                "totalRequests",   requests,
                "allowed",         allowed,
                "denied",          denied
        )));
    }
}
