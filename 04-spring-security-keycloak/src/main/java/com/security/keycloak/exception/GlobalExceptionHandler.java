package com.security.keycloak.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * GlobalExceptionHandler — Concept: RFC 7807 Problem Details for Security Errors
 *
 * Spring Security throws specific exception types that, without a custom handler,
 * result in HTML error pages or Spring's default JSON body — neither of which is
 * suitable for a REST API consumed by frontend/mobile apps.
 *
 * This handler translates security exceptions to RFC 7807 ProblemDetail responses:
 *  - AccessDeniedException     → 403 Forbidden
 *  - AuthenticationException   → 401 Unauthorized
 *  - JwtException               → 401 (token invalid/expired)
 *  - OAuth2AuthenticationException → 401
 *  - MethodArgumentNotValidException → 400 (validation)
 *  - RuntimeException (generic) → 500 (with no internal details leaked)
 *
 * Security note: NEVER include:
 *  - Stack traces in responses
 *  - Internal class names
 *  - Database error messages
 *  - Configuration paths
 * Only include information the client needs to handle the error correctly.
 *
 * Note: AccessDeniedException and AuthenticationException thrown by
 * Spring Security filters are handled by AuthenticationEntryPoint and
 * AccessDeniedHandler in SecurityConfig, NOT here. This handler only
 * catches exceptions thrown by @Controller methods / @Service beans.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // -----------------------------------------------------------------------
    // 403 Forbidden
    // -----------------------------------------------------------------------

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(
            AccessDeniedException ex,
            HttpServletRequest request) {

        log.warn("[ACCESS_DENIED] path={} message={}", request.getRequestURI(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.FORBIDDEN);
        problem.setTitle("Access Denied");
        problem.setDetail("You do not have permission to access this resource.");
        problem.setType(URI.create("https://datatracker.ietf.org/doc/html/rfc6750#section-3.1"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    // -----------------------------------------------------------------------
    // 401 Unauthorized
    // -----------------------------------------------------------------------

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(
            AuthenticationException ex,
            HttpServletRequest request) {

        log.warn("[AUTH_ERROR] path={} type={}", request.getRequestURI(), ex.getClass().getSimpleName());

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.UNAUTHORIZED);
        problem.setTitle("Unauthorized");
        problem.setDetail(buildSafeAuthMessage(ex));
        problem.setType(URI.create("https://datatracker.ietf.org/doc/html/rfc6750#section-3.1"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header("WWW-Authenticate", "Bearer realm=\"masterclass\"")
                .body(problem);
    }

    @ExceptionHandler(JwtException.class)
    public ResponseEntity<ProblemDetail> handleJwtException(
            JwtException ex,
            HttpServletRequest request) {

        // JWT errors: expired, bad signature, missing audience, etc.
        // Log at debug to avoid filling logs with normal token expiries
        log.debug("[JWT_ERROR] path={} error={}", request.getRequestURI(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.UNAUTHORIZED);
        problem.setTitle("Invalid Token");
        problem.setDetail("The provided access token is invalid or has expired.");
        problem.setType(URI.create("https://datatracker.ietf.org/doc/html/rfc7519"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header("WWW-Authenticate", "Bearer error=\"invalid_token\"")
                .body(problem);
    }

    @ExceptionHandler(OAuth2AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleOAuth2Exception(
            OAuth2AuthenticationException ex,
            HttpServletRequest request) {

        log.warn("[OAUTH2_ERROR] path={} errorCode={}", request.getRequestURI(),
                ex.getError().getErrorCode());

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.UNAUTHORIZED);
        problem.setTitle("OAuth2 Authentication Error");
        problem.setDetail(ex.getError().getDescription() != null
                ? ex.getError().getDescription()
                : "OAuth2 authentication failed.");
        problem.setProperty("errorCode", ex.getError().getErrorCode());
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }

    // -----------------------------------------------------------------------
    // 400 Bad Request
    // -----------------------------------------------------------------------

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {

        Map<String, String> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        fe -> fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "Invalid value",
                        (a, b) -> a // keep first error per field
                ));

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle("Validation Failed");
        problem.setDetail("One or more fields failed validation.");
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("fieldErrors", fieldErrors);
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleIllegalArgument(
            IllegalArgumentException ex,
            HttpServletRequest request) {

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle("Bad Request");
        problem.setDetail(ex.getMessage());
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.badRequest().body(problem);
    }

    // -----------------------------------------------------------------------
    // 404 Not Found
    // -----------------------------------------------------------------------

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request) {

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problem.setTitle("Not Found");
        problem.setDetail(ex.getMessage());
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    // -----------------------------------------------------------------------
    // 500 Internal Server Error — NEVER leak internals
    // -----------------------------------------------------------------------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneric(
            Exception ex,
            HttpServletRequest request) {

        // Log full details server-side for debugging
        log.error("[UNHANDLED_ERROR] path={} type={} message={}",
                request.getRequestURI(), ex.getClass().getName(), ex.getMessage(), ex);

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        problem.setTitle("Internal Server Error");
        problem.setDetail("An unexpected error occurred. Please try again later.");
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now());
        // NEVER add: ex.getMessage() — may contain SQL, paths, internal class names
        return ResponseEntity.internalServerError().body(problem);
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private String buildSafeAuthMessage(AuthenticationException ex) {
        if (ex instanceof InsufficientAuthenticationException) {
            return "Full authentication is required to access this resource.";
        }
        // Provide enough info for debugging without leaking internals
        return "Authentication failed. Please provide valid credentials.";
    }
}
