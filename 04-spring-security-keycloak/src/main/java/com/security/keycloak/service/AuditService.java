package com.security.keycloak.service;

import com.security.keycloak.model.AuditEvent;
import com.security.keycloak.repository.AuditEventRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;

/**
 * AuditService — Concept: Security Audit Logging
 *
 * Centralises the recording of security-relevant events. All writes
 * are @Async so they never block the request thread.
 *
 * Design decisions:
 *  1. Async writes — audit events are non-critical for the response.
 *     Slow DB writes don't degrade API latency.
 *  2. Never throw from audit methods — a failed audit must not
 *     fail the business operation.
 *  3. Extract identity from SecurityContext — don't pass username as
 *     a method arg (avoids spoofing).
 *  4. Store userId (sub claim) as stable identifier — username can change.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    @Async
    public void record(AuditEvent.EventType eventType, String details) {
        try {
            AuditEvent event = buildEvent(eventType, details);
            auditEventRepository.save(event);
            log.debug("[AUDIT] {} user={} path={}", eventType,
                    event.getUsername(), event.getRequestPath());
        } catch (Exception e) {
            // Audit failure must never break business flow
            log.error("[AUDIT] Failed to record event {}: {}", eventType, e.getMessage());
        }
    }

    @Async
    public void recordWithStatus(AuditEvent.EventType eventType, String details, int status) {
        try {
            AuditEvent event = buildEvent(eventType, details);
            event.setResponseStatus(status);
            auditEventRepository.save(event);
        } catch (Exception e) {
            log.error("[AUDIT] Failed to record event: {}", e.getMessage());
        }
    }

    public List<AuditEvent> getAuditForUser(String username) {
        return auditEventRepository.findByUsernameOrderByTimestampDesc(username);
    }

    public List<AuditEvent> getRecentAudit(int hours) {
        return auditEventRepository.findByTimestampAfterOrderByTimestampDesc(
                LocalDateTime.now().minusHours(hours));
    }

    private AuditEvent buildEvent(AuditEvent.EventType eventType, String details) {
        AuditEvent event = new AuditEvent();
        event.setEventType(eventType);
        event.setDetails(details);
        event.setTimestamp(LocalDateTime.now());

        // Extract identity from current SecurityContext
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            Jwt jwt = jwtAuth.getToken();
            event.setUsername(jwtAuth.getName());
            event.setUserId(jwt.getSubject());
        }

        // Extract HTTP request info if available
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest req = attrs.getRequest();
                event.setRequestPath(req.getRequestURI());
                event.setHttpMethod(req.getMethod());
                event.setIpAddress(extractClientIp(req));
            }
        } catch (Exception ignored) {}

        return event;
    }

    /**
     * Extract real client IP, respecting reverse proxy headers.
     * X-Forwarded-For format: "client, proxy1, proxy2"
     * Only trust this header if the app is behind a trusted proxy.
     */
    private String extractClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
