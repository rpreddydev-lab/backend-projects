package com.emailmaster.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Custom email application settings, bound from {@code app.email.*}.
 *
 * <p>Spring's built-in {@code spring.mail.*} properties configure
 * {@link org.springframework.mail.javamail.JavaMailSender}. These
 * properties configure application-level behaviour: retry, rate-limiting,
 * defaults etc.
 */
@ConfigurationProperties(prefix = "app.email")
@Validated
public class EmailProperties {

    /** Default "From" address used when the caller does not specify one. */
    @NotBlank
    private String defaultFrom = "noreply@emailmaster.com";

    /** Display name shown in the From header. */
    private String defaultFromName = "Email Masterclass";

    /** Maximum send attempts before a record is marked PERMANENTLY_FAILED. */
    @Min(1)
    private int maxRetryAttempts = 3;

    /** Delay in minutes between automatic retry attempts. */
    @Min(1)
    private int retryDelayMinutes = 5;

    /** Maximum emails per minute per sender (rate limiting). 0 = unlimited. */
    @Min(0)
    private int rateLimit = 60;

    /** Whether to save every email to the audit table. */
    private boolean auditEnabled = true;

    /** Async thread pool size for @Async email dispatch. */
    @Min(1)
    private int asyncPoolSize = 10;

    /** Base URL used in email links (e.g. password-reset, unsubscribe). */
    @NotBlank
    private String baseUrl = "http://localhost:8080";

    /** Allowed "From" domains; empty = allow any. */
    private List<String> allowedFromDomains = List.of();

    public String getDefaultFrom() { return defaultFrom; }
    public void setDefaultFrom(String defaultFrom) { this.defaultFrom = defaultFrom; }

    public String getDefaultFromName() { return defaultFromName; }
    public void setDefaultFromName(String defaultFromName) { this.defaultFromName = defaultFromName; }

    public int getMaxRetryAttempts() { return maxRetryAttempts; }
    public void setMaxRetryAttempts(int maxRetryAttempts) { this.maxRetryAttempts = maxRetryAttempts; }

    public int getRetryDelayMinutes() { return retryDelayMinutes; }
    public void setRetryDelayMinutes(int retryDelayMinutes) { this.retryDelayMinutes = retryDelayMinutes; }

    public int getRateLimit() { return rateLimit; }
    public void setRateLimit(int rateLimit) { this.rateLimit = rateLimit; }

    public boolean isAuditEnabled() { return auditEnabled; }
    public void setAuditEnabled(boolean auditEnabled) { this.auditEnabled = auditEnabled; }

    public int getAsyncPoolSize() { return asyncPoolSize; }
    public void setAsyncPoolSize(int asyncPoolSize) { this.asyncPoolSize = asyncPoolSize; }

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public List<String> getAllowedFromDomains() { return allowedFromDomains; }
    public void setAllowedFromDomains(List<String> allowedFromDomains) { this.allowedFromDomains = allowedFromDomains; }
}
