package com.security.keycloak.security;

import com.security.keycloak.model.AuditEvent;
import com.security.keycloak.service.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * SecurityEventListener — Concept: Spring Security Event System
 *
 * Spring Security publishes application events for key security lifecycle moments.
 * Subscribing with @EventListener decouples audit/alerting logic from auth code.
 *
 * Available events (Spring Security 6):
 *
 *  Authentication events (spring-security-core):
 *   AuthenticationSuccessEvent         — successful login / token validation
 *   AbstractAuthenticationFailureEvent — bad credentials, expired token, etc.
 *     ↳ BadCredentialsEvent
 *     ↳ DisabledException
 *     ↳ AccountExpiredEvent
 *
 *  Authorization events (spring-security-core, since 5.7):
 *   AuthorizationGrantedEvent          — access allowed
 *   AuthorizationDeniedEvent           — access denied (403)
 *
 * Note: AuthorizationDeniedEvent is very noisy (fires for every 403).
 * Log only at WARN level and don't audit every single denial.
 *
 * These events fire on Spring's ApplicationEventMulticaster (synchronous by default).
 * Annotate with @Async and configure a task executor to avoid blocking auth threads.
 */
@Component
public class SecurityEventListener {

    private static final Logger log = LoggerFactory.getLogger(SecurityEventListener.class);

    private final AuditService auditService;

    public SecurityEventListener(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * Fired on every successful JWT validation.
     * In a resource server, this fires on every authenticated request (high volume).
     * Only log at DEBUG to avoid log flooding.
     */
    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        if (event.getAuthentication() instanceof JwtAuthenticationToken jwtAuth) {
            log.debug("[SECURITY] AUTH_SUCCESS principal={} authorities={}",
                    jwtAuth.getName(), jwtAuth.getAuthorities());
            // Avoid recording every request — only on explicit login events
            // For web apps with session login, record here.
        }
    }

    /**
     * Fired on any authentication failure:
     *  - Expired JWT → JwtValidationException
     *  - Invalid signature → JwtException
     *  - Missing/malformed token → handled before auth, may not fire this event
     */
    @EventListener
    public void onAuthenticationFailure(AbstractAuthenticationFailureEvent event) {
        String principal = event.getAuthentication() != null
                ? event.getAuthentication().getName() : "unknown";
        String reason = event.getException().getMessage();

        log.warn("[SECURITY] AUTH_FAILURE principal={} reason={}", principal, reason);
        auditService.record(AuditEvent.EventType.AUTH_FAILURE,
                "Authentication failed: " + reason);
    }

    /**
     * Fired when Spring Security denies access (403).
     * The event carries the Authentication that was denied and the
     * authorization decision result.
     */
    @EventListener
    public void onAuthorizationDenied(AuthorizationDeniedEvent<?> event) {
        String principal = (event.getAuthentication() != null
                && event.getAuthentication().get() != null)
                ? event.getAuthentication().get().getName() : "anonymous";

        log.warn("[SECURITY] ACCESS_DENIED principal={} decision={}",
                principal, event.getAuthorizationDecision());
        auditService.record(AuditEvent.EventType.ACCESS_DENIED,
                "Access denied for principal: " + principal);
    }
}
