package com.audit.domain;

import org.hibernate.envers.RevisionListener;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * CustomRevisionEntityListener — Envers RevisionListener that populates
 * username and client IP into each new revision.
 *
 * Envers creates a new instance of this listener per revision (no Spring
 * injection), so we use static SecurityContext access.
 */
public class CustomRevisionEntityListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        CustomRevisionEntity rev = (CustomRevisionEntity) revisionEntity;

        // ── Username from SecurityContext ────────────────────────────────────
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !"anonymousUser".equals(auth.getPrincipal())) {
            rev.setUsername(auth.getName());
        } else {
            rev.setUsername("system");
        }

        // ── Client IP from current HTTP request (if available) ───────────────
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                String ip = attrs.getRequest().getHeader("X-Forwarded-For");
                if (ip == null || ip.isBlank()) {
                    ip = attrs.getRequest().getRemoteAddr();
                }
                rev.setClientIp(ip);
            }
        } catch (Exception ignored) {
            // Not in a request context (e.g. batch, test)
        }
    }
}
