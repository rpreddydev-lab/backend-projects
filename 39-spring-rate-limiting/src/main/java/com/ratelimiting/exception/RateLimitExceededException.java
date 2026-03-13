package com.ratelimiting.exception;

import com.ratelimiting.model.RateLimitResult;

/**
 * Thrown when a rate limit is exceeded. Maps to HTTP 429.
 */
public class RateLimitExceededException extends RuntimeException {

    private final RateLimitResult result;

    public RateLimitExceededException(RateLimitResult result) {
        super("Rate limit exceeded. Retry after " + result.getResetAfterSeconds() + " seconds.");
        this.result = result;
    }

    public RateLimitResult getResult() { return result; }
}
