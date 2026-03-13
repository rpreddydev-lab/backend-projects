package com.resilience.controller;

import com.resilience.service.ReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * REST API for Report + TimeLimiter demos.
 *
 * The underlying report generation always takes 2.5s.
 * The TimeLimiter is configured to cancel after 1s → always hits fallback.
 *
 * Try:
 *   GET /api/reports/generate/sales        → TimeLimiter fallback
 *   GET /api/reports/generate-cb/monthly   → TimeLimiter + CircuitBreaker combined
 *
 * After 3 consecutive timeouts on /generate-cb, the circuit opens
 * and subsequent calls skip the async call entirely.
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /** Demo: @TimeLimiter with fallback */
    @GetMapping("/generate/{type}")
    public CompletableFuture<ResponseEntity<Map<String, String>>> generateReport(
            @PathVariable String type) {
        return reportService.generateReport(type)
                .thenApply(result -> ResponseEntity.ok(Map.of("report", result)));
    }

    /** Demo: @TimeLimiter + @CircuitBreaker combined */
    @GetMapping("/generate-cb/{type}")
    public CompletableFuture<ResponseEntity<Map<String, String>>> generateReportWithCB(
            @PathVariable String type) {
        return reportService.generateReportWithCB(type)
                .thenApply(result -> ResponseEntity.ok(Map.of("report", result)));
    }
}
