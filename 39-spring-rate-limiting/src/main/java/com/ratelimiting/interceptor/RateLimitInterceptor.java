package com.ratelimiting.interceptor;

import com.ratelimiting.annotation.RateLimited;
import com.ratelimiting.exception.RateLimitExceededException;
import com.ratelimiting.model.Plan;
import com.ratelimiting.model.RateLimitResult;
import com.ratelimiting.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Intercepts every request to check {@link RateLimited} annotations.
 * Adds standard rate-limit response headers and throws
 * {@link RateLimitExceededException} (→ HTTP 429) when the limit is exceeded.
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    public static final String HEADER_LIMIT     = "X-Rate-Limit-Limit";
    public static final String HEADER_REMAINING = "X-Rate-Limit-Remaining";
    public static final String HEADER_RESET     = "X-Rate-Limit-Reset";
    public static final String HEADER_RETRY     = "Retry-After";

    private final RateLimitService rateLimitService;

    public RateLimitInterceptor(RateLimitService rateLimitService) {
        this.rateLimitService = rateLimitService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                              HttpServletResponse response,
                              Object handler) {
        if (!(handler instanceof HandlerMethod hm)) return true;

        // Prefer method-level annotation; fall back to class-level
        RateLimited annotation = hm.getMethodAnnotation(RateLimited.class);
        if (annotation == null) {
            annotation = hm.getBeanType().getAnnotation(RateLimited.class);
        }
        if (annotation == null) return true;

        RateLimitResult result = evaluate(annotation, request);
        addHeaders(response, result);

        if (!result.isAllowed()) {
            throw new RateLimitExceededException(result);
        }
        return true;
    }

    // -----------------------------------------------------------------------

    private RateLimitResult evaluate(RateLimited annotation, HttpServletRequest request) {
        long limit         = annotation.limit();
        int  windowSeconds = annotation.windowSeconds();
        return switch (annotation.keyStrategy()) {
            case IP     -> rateLimitService.check("ip:" + resolveIp(request), limit, windowSeconds);
            case API_KEY -> {
                String apiKey = request.getHeader("X-Api-Key");
                if (apiKey == null || apiKey.isBlank()) apiKey = "anonymous";
                // honour per-key overrides but cap at annotation limit if lower
                int keyLimit = rateLimitService.resolveApiKeyLimit(apiKey);
                yield rateLimitService.check("apikey:" + apiKey, Math.min(limit, keyLimit), windowSeconds);
            }
            case PLAN   -> {
                String planHeader = request.getHeader("X-User-Plan");
                Plan plan = parsePlan(planHeader);
                String userId = request.getHeader("X-User-Id");
                if (userId == null) userId = resolveIp(request);
                yield rateLimitService.checkByPlan(userId, plan);
            }
            case GLOBAL -> rateLimitService.check(
                    "global:" + request.getRequestURI(), limit, windowSeconds);
        };
    }

    private static void addHeaders(HttpServletResponse response, RateLimitResult result) {
        response.setHeader(HEADER_LIMIT,     String.valueOf(result.getLimit()));
        response.setHeader(HEADER_REMAINING, String.valueOf(result.getRemaining()));
        response.setHeader(HEADER_RESET,     String.valueOf(result.getResetAfterSeconds()));
        if (!result.isAllowed()) {
            response.setHeader(HEADER_RETRY, String.valueOf(result.getResetAfterSeconds()));
        }
    }

    private static String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static Plan parsePlan(String value) {
        if (value == null) return Plan.FREE;
        try {
            return Plan.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            return Plan.FREE;
        }
    }
}
