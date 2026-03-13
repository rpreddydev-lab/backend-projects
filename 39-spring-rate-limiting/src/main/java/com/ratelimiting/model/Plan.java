package com.ratelimiting.model;

/**
 * Subscription plan that governs how many requests a client is allowed.
 */
public enum Plan {
    FREE(10, 60),        // 10 requests per 60 seconds
    PRO(100, 60),        // 100 requests per 60 seconds
    ENTERPRISE(1000, 60); // 1000 requests per 60 seconds

    private final int requestsPerWindow;
    private final int windowSeconds;

    Plan(int requestsPerWindow, int windowSeconds) {
        this.requestsPerWindow = requestsPerWindow;
        this.windowSeconds = windowSeconds;
    }

    public int getRequestsPerWindow() { return requestsPerWindow; }
    public int getWindowSeconds() { return windowSeconds; }
}
