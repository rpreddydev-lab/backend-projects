package com.i18n.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

/**
 * Generic API response wrapper returned by all REST endpoints.
 *
 * @param <T> the payload type
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        Map<String, String> errors,
        Instant timestamp,
        String locale
) {

    // ── Factory helpers ───────────────────────────────────────────────────────

    public static <T> ApiResponse<T> ok(T data, String message, String locale) {
        return new ApiResponse<>(true, message, data, null, Instant.now(), locale);
    }

    public static <T> ApiResponse<T> ok(T data, String locale) {
        return ok(data, null, locale);
    }

    public static <T> ApiResponse<T> error(String message, String locale) {
        return new ApiResponse<>(false, message, null, null, Instant.now(), locale);
    }

    public static <T> ApiResponse<T> validationError(
            String message, Map<String, String> errors, String locale) {
        return new ApiResponse<>(false, message, null, errors, Instant.now(), locale);
    }
}
