package com.validation.exception;

import com.validation.dto.ValidationErrorResponse;
import com.validation.dto.ValidationErrorResponse.Violation;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Global exception handler for validation errors.
 *
 * Handles two types:
 * 1. MethodArgumentNotValidException — thrown by @Valid / @Validated on @RequestBody
 * 2. ConstraintViolationException    — thrown by @Validated on @PathVariable / @RequestParam
 *                                      or method-level validation
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles @RequestBody validation failures (@Valid or @Validated).
     * Returns a list of field-level violations with rejected values.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationErrorResponse> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex) {

        List<Violation> violations = ex.getBindingResult()
                .getAllErrors()
                .stream()
                .map(error -> {
                    String field         = (error instanceof FieldError fe) ? fe.getField() : error.getObjectName();
                    String message       = error.getDefaultMessage();
                    Object rejectedValue = (error instanceof FieldError fe) ? fe.getRejectedValue() : null;
                    return new Violation(field, message, rejectedValue);
                })
                .sorted((a, b) -> a.getField().compareTo(b.getField()))
                .collect(Collectors.toList());

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ValidationErrorResponse(400, "Validation Failed", violations));
    }

    /**
     * Handles method-level / path-variable validation failures.
     * Thrown when @Validated is on the class and @NotNull etc. on @PathVariable.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ValidationErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex) {

        List<Violation> violations = ex.getConstraintViolations()
                .stream()
                .map(cv -> {
                    String field         = extractFieldName(cv);
                    String message       = cv.getMessage();
                    Object rejectedValue = cv.getInvalidValue();
                    return new Violation(field, message, rejectedValue);
                })
                .sorted((a, b) -> a.getField().compareTo(b.getField()))
                .collect(Collectors.toList());

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ValidationErrorResponse(400, "Constraint Violation", violations));
    }

    /**
     * Fallback for other runtime errors.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ValidationErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ValidationErrorResponse(400, ex.getMessage(), List.of()));
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private String extractFieldName(ConstraintViolation<?> cv) {
        String path = cv.getPropertyPath().toString();
        // Path is like "methodName.paramName" — return just the last segment
        int dot = path.lastIndexOf('.');
        return dot >= 0 ? path.substring(dot + 1) : path;
    }
}
