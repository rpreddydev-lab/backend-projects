package com.security.keycloak.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * PublicController — Concept: Fully Public Endpoints (No Authentication)
 *
 * These endpoints match the permitAll() rule in SecurityConfig.
 * No Bearer token is required or checked.
 *
 * Use cases for public endpoints:
 *  - Health checks (load balancer probes)
 *  - API version info
 *  - Public catalog browsing (read-only, non-sensitive)
 *  - OAuth2 callback handling
 */
@RestController
@RequestMapping("/api/public")
public class PublicController {

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
            "status", "UP",
            "timestamp", Instant.now().toString(),
            "service", "spring-security-keycloak-masterclass"
        );
    }

    @GetMapping("/info")
    public Map<String, String> info() {
        return Map.of(
            "name", "Spring Security Keycloak Masterclass",
            "auth", "Keycloak OAuth2 / JWT",
            "endpoints", "/api/public/**, /api/user/**, /api/products/**, /api/manager/**, /api/admin/**"
        );
    }
}
