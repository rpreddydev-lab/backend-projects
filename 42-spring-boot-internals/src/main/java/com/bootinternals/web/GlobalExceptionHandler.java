package com.bootinternals.web;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

/**
 * GlobalExceptionHandler — @ControllerAdvice for centralised exception handling.
 *
 * INTERVIEW KEY POINTS:
 *  1. @ControllerAdvice + @ExceptionHandler replaces per-controller try/catch.
 *  2. Spring picks the MOST SPECIFIC exception handler (closest superclass wins).
 *  3. @ResponseStatus on the exception class also works, but @ExceptionHandler
 *     gives more control (custom body, headers).
 *  4. @RestControllerAdvice = @ControllerAdvice + @ResponseBody.
 *  5. ProblemDetail (RFC 7807) is the Spring 6+ standard error format.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("[EXCEPTION-HANDLER] IllegalArgumentException: {}", ex.getMessage());
        return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "error", ex.getMessage(),
                "timestamp", Instant.now().toString()
        ));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(ResourceNotFoundException ex) {
        log.warn("[EXCEPTION-HANDLER] ResourceNotFoundException: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                "success", false,
                "error", ex.getMessage(),
                "timestamp", Instant.now().toString()
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneral(Exception ex) {
        log.error("[EXCEPTION-HANDLER] Unhandled exception: {}", ex.getMessage(), ex);
        return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "error", "Internal server error",
                "timestamp", Instant.now().toString()
        ));
    }

    // Domain exception co-located for convenience
    public static class ResourceNotFoundException extends RuntimeException {
        public ResourceNotFoundException(String msg) { super(msg); }
    }
}
