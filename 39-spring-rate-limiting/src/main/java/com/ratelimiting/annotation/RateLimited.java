package com.ratelimiting.annotation;

import java.lang.annotation.*;

/**
 * Marks a controller method (or class) as rate-limited.
 *
 * <pre>
 * {@code @RateLimited(limit = 5, windowSeconds = 10, keyStrategy = KeyStrategy.IP)}
 * </pre>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimited {

    /** Maximum number of requests allowed within the window. */
    long limit() default 10;

    /** Window size in seconds. */
    int windowSeconds() default 60;

    /** How to derive the rate-limit key from the request. */
    KeyStrategy keyStrategy() default KeyStrategy.IP;

    enum KeyStrategy {
        /** Limit per client IP address. */
        IP,
        /** Limit per X-Api-Key header. */
        API_KEY,
        /** Limit per X-User-Plan header (FREE / PRO / ENTERPRISE). */
        PLAN,
        /** Global limit across all clients for this endpoint. */
        GLOBAL
    }
}
