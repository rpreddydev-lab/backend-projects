package com.validation.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Structured validation error response:
 * {
 *   "timestamp": "...",
 *   "status": 400,
 *   "error": "Validation Failed",
 *   "violations": [
 *     { "field": "email", "message": "must be a valid email", "rejectedValue": "bad-email" }
 *   ]
 * }
 */
public class ValidationErrorResponse {

    private final LocalDateTime timestamp;
    private final int status;
    private final String error;
    private final List<Violation> violations;

    public ValidationErrorResponse(int status, String error, List<Violation> violations) {
        this.timestamp  = LocalDateTime.now();
        this.status     = status;
        this.error      = error;
        this.violations = violations;
    }

    public LocalDateTime getTimestamp() { return timestamp; }
    public int getStatus()              { return status; }
    public String getError()            { return error; }
    public List<Violation> getViolations() { return violations; }

    // ─── Inner class ──────────────────────────────────────────────────────────

    public static class Violation {
        private final String field;
        private final String message;
        private final Object rejectedValue;

        public Violation(String field, String message, Object rejectedValue) {
            this.field         = field;
            this.message       = message;
            this.rejectedValue = rejectedValue;
        }

        public String getField()         { return field; }
        public String getMessage()       { return message; }
        public Object getRejectedValue() { return rejectedValue; }
    }
}
