package com.ratelimiting.model;

/**
 * Result of a rate-limit check.
 */
public class RateLimitResult {

    private final boolean allowed;
    private final long remaining;
    private final long limit;
    private final long resetAfterSeconds;

    public RateLimitResult(boolean allowed, long remaining, long limit, long resetAfterSeconds) {
        this.allowed = allowed;
        this.remaining = remaining;
        this.limit = limit;
        this.resetAfterSeconds = resetAfterSeconds;
    }

    public boolean isAllowed()          { return allowed; }
    public long getRemaining()          { return remaining; }
    public long getLimit()              { return limit; }
    public long getResetAfterSeconds()  { return resetAfterSeconds; }

    @Override
    public String toString() {
        return "RateLimitResult{allowed=" + allowed + ", remaining=" + remaining
                + ", limit=" + limit + ", resetAfterSeconds=" + resetAfterSeconds + '}';
    }
}
