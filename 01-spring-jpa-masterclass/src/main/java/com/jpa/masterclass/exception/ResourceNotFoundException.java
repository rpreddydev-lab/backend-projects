package com.jpa.masterclass.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * ============================================================
 * LESSON: Custom Exceptions
 * ============================================================
 *
 * @ResponseStatus maps the exception to an HTTP status code.
 * When thrown and not caught, Spring returns 404 automatically.
 *
 * Combine with @ControllerAdvice for structured error responses.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Long id) {
        super(resource + " not found with id: " + id);
    }

    public ResourceNotFoundException(String resource, String field, String value) {
        super(resource + " not found with " + field + ": " + value);
    }
}
