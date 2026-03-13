package com.resilience.service;

import com.resilience.client.ExternalPaymentClient;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Demonstrates the TimeLimiter pattern.
 *
 * @TimeLimiter cancels the CompletableFuture if it does not complete within
 * the configured timeout (cancelRunningFuture=true by default).
 *
 * Configured timeout: 1s
 * The ExternalPaymentClient.generateReport() always takes 2.5s → always times out.
 *
 * Also demonstrates combining patterns:
 *   @TimeLimiter + @Retry         → retry the timed-out call
 *   @TimeLimiter + @CircuitBreaker → open circuit after repeated timeouts
 */
@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);

    private final ExternalPaymentClient paymentClient;

    public ReportService(ExternalPaymentClient paymentClient) {
        this.paymentClient = paymentClient;
    }

    /**
     * Simple TimeLimiter — times out after 1 second, falls back to cached report.
     * Must return CompletableFuture — TimeLimiter requires async execution.
     */
    @TimeLimiter(name = "reportService", fallbackMethod = "reportFallback")
    public CompletableFuture<String> generateReport(String reportType) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.info("Generating {} report...", reportType);
                return paymentClient.generateReport(reportType);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Report generation interrupted", e);
            }
        });
    }

    public CompletableFuture<String> reportFallback(String reportType, Throwable ex) {
        log.warn("Report timed out for type '{}'. Cause: {}", reportType, ex.getMessage());
        return CompletableFuture.completedFuture(
                "TIMEOUT_FALLBACK: cached " + reportType + " report from last run");
    }

    /**
     * TimeLimiter + CircuitBreaker combined.
     * After 3 consecutive timeouts the circuit OPENS,
     * and all subsequent requests skip the slow call entirely.
     *
     * NOTE: annotation order matters — TimeLimiter is the outer decorator,
     * CircuitBreaker is inner. Both annotations applied on same method.
     */
    @TimeLimiter(name = "reportService", fallbackMethod = "combinedFallback")
    @CircuitBreaker(name = "reportServiceCB", fallbackMethod = "combinedFallback")
    public CompletableFuture<String> generateReportWithCB(String reportType) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.info("Generating {} report (with CB)...", reportType);
                return paymentClient.generateReport(reportType);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Report generation interrupted", e);
            }
        });
    }

    public CompletableFuture<String> combinedFallback(String reportType, Throwable ex) {
        log.warn("Combined fallback triggered for '{}'. Cause: {}", reportType, ex.getMessage());
        return CompletableFuture.completedFuture(
                "COMBINED_FALLBACK: " + reportType + " report unavailable, circuit may be open");
    }
}
