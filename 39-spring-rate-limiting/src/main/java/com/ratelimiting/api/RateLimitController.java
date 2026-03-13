package com.ratelimiting.api;

import com.ratelimiting.model.Plan;
import com.ratelimiting.model.RateLimitResult;
import com.ratelimiting.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Exposes rate-limit status queries and admin operations.
 */
@RestController
@RequestMapping("/api/rate-limit")
public class RateLimitController {

    private final RateLimitService rateLimitService;

    public RateLimitController(RateLimitService rateLimitService) {
        this.rateLimitService = rateLimitService;
    }

    /** Check remaining quota for the caller's IP. */
    @GetMapping("/status/ip")
    public ResponseEntity<RateLimitInfo> statusByIp(HttpServletRequest request) {
        String ip = resolveIp(request);
        RateLimitResult result = rateLimitService.checkByIp(ip);
        return ResponseEntity.ok(RateLimitInfo.from(result, "ip", ip));
    }

    /** Check remaining quota for a given API key (query param). */
    @GetMapping("/status/api-key")
    public ResponseEntity<RateLimitInfo> statusByApiKey(@RequestParam String key) {
        RateLimitResult result = rateLimitService.checkByApiKey(key);
        return ResponseEntity.ok(RateLimitInfo.from(result, "api_key", key));
    }

    /** Check remaining quota for a user+plan combination. */
    @GetMapping("/status/plan")
    public ResponseEntity<RateLimitInfo> statusByPlan(@RequestParam String userId,
                                                       @RequestParam Plan plan) {
        RateLimitResult result = rateLimitService.checkByPlan(userId, plan);
        return ResponseEntity.ok(RateLimitInfo.from(result, "plan", plan.name() + ":" + userId));
    }

    // -----------------------------------------------------------------------

    private static String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return request.getRemoteAddr();
    }

    record RateLimitInfo(boolean allowed, long limit, long remaining,
                          long resetAfterSeconds, String keyType, String key) {
        static RateLimitInfo from(RateLimitResult r, String keyType, String key) {
            return new RateLimitInfo(r.isAllowed(), r.getLimit(), r.getRemaining(),
                    r.getResetAfterSeconds(), keyType, key);
        }
    }
}
