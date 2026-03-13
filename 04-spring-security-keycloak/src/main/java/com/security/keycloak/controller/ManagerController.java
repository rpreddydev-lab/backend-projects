package com.security.keycloak.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * ManagerController — Concept: Role-Specific Endpoints
 *
 * Demonstrates ROLE_manager access — a mid-tier role between user and admin.
 * Keycloak role hierarchy must be configured in the realm:
 *
 *   Realm roles: user < manager < admin
 *
 * Note: Keycloak does NOT enforce role hierarchy automatically.
 * If you want "admin implies manager implies user", either:
 *   a) Assign all three roles to admin users in Keycloak, OR
 *   b) Use Spring Security's RoleHierarchy bean (see RoleHierarchyConfig)
 *
 * URL: /api/manager/**  → hasRole("manager") in SecurityConfig
 */
@RestController
@RequestMapping("/api/manager")
@PreAuthorize("hasAnyRole('manager', 'admin')")
public class ManagerController {

    @GetMapping("/dashboard")
    public Map<String, String> dashboard(Authentication authentication) {
        return Map.of(
            "message", "Manager dashboard",
            "user", authentication.getName(),
            "note", "Accessible to ROLE_manager and ROLE_admin"
        );
    }

    @GetMapping("/reports")
    @PreAuthorize("hasRole('admin')")  // method-level overrides class-level
    public Map<String, String> reports(Authentication authentication) {
        return Map.of(
            "message", "Full reports — admin only",
            "user", authentication.getName()
        );
    }
}
