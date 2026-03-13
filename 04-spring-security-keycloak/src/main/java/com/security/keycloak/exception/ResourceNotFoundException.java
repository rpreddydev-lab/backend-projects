package com.security.keycloak.exception;

/**
 * ResourceNotFoundException — thrown when a requested entity is not found.
 *
 * Mapped to HTTP 404 by GlobalExceptionHandler.
 * Using a dedicated exception type (rather than generic RuntimeException) allows
 * the handler to give a clean 404 response without leaking the generic 500 path.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public ResourceNotFoundException(String resourceType, Object id) {
        super(resourceType + " not found with id: " + id);
    }
}
