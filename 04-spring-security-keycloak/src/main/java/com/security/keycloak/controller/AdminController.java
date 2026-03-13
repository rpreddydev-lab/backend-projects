package com.security.keycloak.controller;

import com.security.keycloak.model.AuditEvent;
import com.security.keycloak.service.AuditService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * AdminController — Concept: Admin-Only Endpoints + Audit Access
 *
 * All endpoints here require ROLE_admin (enforced both at URL level in
 * SecurityConfig AND via @PreAuthorize for defense in depth).
 *
 * Defense-in-depth principle:
 *  Don't rely on a single security control. Apply URL rules AND method
 *  security AND controller-level @PreAuthorize. If one layer is
 *  misconfigured, others still protect the resource.
 *
 * URL: /api/admin/**  → hasRole("admin") in SecurityConfig
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('admin')")    // class-level — applies to ALL methods
public class AdminController {

    private final AuditService auditService;

    public AdminController(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * GET /api/admin/audit — last 24h of all security events.
     * Used by security dashboards and compliance reports.
     */
    @GetMapping("/audit")
    public List<AuditEvent> getRecentAudit(@RequestParam(defaultValue = "24") int hours) {
        return auditService.getRecentAudit(hours);
    }

    /**
     * GET /api/admin/audit/{username} — audit trail for a specific user.
     * Use case: investigating suspicious activity.
     */
    @GetMapping("/audit/{username}")
    public List<AuditEvent> getUserAudit(@PathVariable String username) {
        return auditService.getAuditForUser(username);
    }

    /**
     * GET /api/admin/info — returns Keycloak/security config info.
     * Useful for debugging token/role issues in production.
     */
    @GetMapping("/info")
    public Map<String, String> adminInfo() {
        return Map.of(
            "description", "Admin endpoint — ROLE_admin required",
            "note", "All requests to /api/admin/** are audit-logged"
        );
    }
}
