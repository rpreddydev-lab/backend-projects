package com.ratelimiting.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Binds {@code rate-limiting.*} properties from application.yml.
 */
@Component
@ConfigurationProperties(prefix = "rate-limiting")
public class RateLimitProperties {

    /** Default requests per window for unknown API keys. */
    private int defaultLimit = 20;

    /** Default window size in seconds. */
    private int windowSeconds = 60;

    /** Per API-key overrides: apiKey → requests-per-window */
    private Map<String, Integer> apiKeyLimits = new HashMap<>();

    public int getDefaultLimit()              { return defaultLimit; }
    public void setDefaultLimit(int v)        { this.defaultLimit = v; }
    public int getWindowSeconds()             { return windowSeconds; }
    public void setWindowSeconds(int v)       { this.windowSeconds = v; }
    public Map<String, Integer> getApiKeyLimits()           { return apiKeyLimits; }
    public void setApiKeyLimits(Map<String, Integer> v)     { this.apiKeyLimits = v; }
}
