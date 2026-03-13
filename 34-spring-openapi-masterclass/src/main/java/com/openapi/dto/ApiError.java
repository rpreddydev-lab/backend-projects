package com.openapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Standard API error response.
 *
 * Returned by {@link com.openapi.api.GlobalExceptionHandler} for all error cases.
 * Documented with @Schema so Swagger UI shows the error structure.
 */
@Schema(description = "Standard API error response body")
public class ApiError {

    @Schema(description = "HTTP status code", example = "404")
    private int status;

    @Schema(description = "Short error title", example = "Resource Not Found")
    private String title;

    @Schema(description = "Detailed error message", example = "Product not found: 42")
    private String detail;

    @Schema(description = "Timestamp of the error")
    private Instant timestamp = Instant.now();

    @Schema(description = "Per-field validation errors (only present on 400 validation failures)")
    private List<Map<String, String>> fieldErrors;

    public ApiError() {}

    public ApiError(int status, String title, String detail) {
        this.status = status;
        this.title  = title;
        this.detail = detail;
    }

    // ── Getters / Setters ──────────────────────────────────────────────────

    public int getStatus() { return status; }
    public void setStatus(int status) { this.status = status; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
    public List<Map<String, String>> getFieldErrors() { return fieldErrors; }
    public void setFieldErrors(List<Map<String, String>> fieldErrors) { this.fieldErrors = fieldErrors; }
}
