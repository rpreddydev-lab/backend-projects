package com.i18n.exception;

import com.i18n.dto.ApiResponse;
import com.i18n.service.MessageService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ValidationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Translates exceptions into locale-aware JSON error responses.
 *
 * <p>All user-facing messages are resolved from the MessageSource so they are
 * automatically translated to the request locale.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private final MessageService messageService;

    public GlobalExceptionHandler(MessageService messageService) {
        this.messageService = messageService;
    }

    // ── Bean Validation errors (from @Valid on @RequestBody) ──────────────────

    /**
     * Handles {@code @Valid} / {@code @Validated} constraint violations on
     * request bodies ({@link MethodArgumentNotValidException}).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(
            MethodArgumentNotValidException ex, Locale locale) {

        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe ->
                errors.put(fe.getField(), fe.getDefaultMessage()));

        String msg = messageService.getMessage("error.validationFailed", locale);
        return ResponseEntity.badRequest()
                .body(ApiResponse.validationError(msg, errors, locale.toLanguageTag()));
    }

    // ── ConstraintViolationException (method-level / path/query params) ───────

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(
            ConstraintViolationException ex, Locale locale) {

        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> cv : ex.getConstraintViolations()) {
            String field = cv.getPropertyPath().toString();
            errors.put(field, cv.getMessage());
        }
        String msg = messageService.getMessage("error.validationFailed", locale);
        return ResponseEntity.badRequest()
                .body(ApiResponse.validationError(msg, errors, locale.toLanguageTag()));
    }

    // ── Raw ValidationException (e.g. message interpolation failure) ─────────

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleRawValidation(
            ValidationException ex, Locale locale) {

        // Unwrap ConstraintViolationException if it's the cause
        if (ex.getCause() instanceof ConstraintViolationException cve) {
            return handleConstraintViolation(cve, locale);
        }
        String msg = messageService.getMessage("error.validationFailed", locale);
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(msg, locale.toLanguageTag()));
    }

    // ── 404 ───────────────────────────────────────────────────────────────────

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(
            NoResourceFoundException ex, Locale locale) {

        String msg = messageService.getMessage("error.notFound", locale,
                ex.getResourcePath());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(msg, locale.toLanguageTag()));
    }

    // ── Type mismatch (bad path / query param) ────────────────────────────────

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, Locale locale) {

        String msg = messageService.getMessage("error.badRequest", locale,
                ex.getName() + " has invalid value '" + ex.getValue() + "'");
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(msg, locale.toLanguageTag()));
    }

    // ── Catch-all ─────────────────────────────────────────────────────────────

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneric(
            Exception ex, Locale locale) {

        String msg = messageService.getMessage("error.internalError", locale);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(msg, locale.toLanguageTag()));
    }
}
