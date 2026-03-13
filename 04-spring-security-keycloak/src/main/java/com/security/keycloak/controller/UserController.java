package com.security.keycloak.controller;

import com.security.keycloak.dto.UserInfoResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * UserController — Concept: Accessing JWT Claims from Controllers
 *
 * Demonstrates three ways to access the authenticated principal in a controller:
 *
 *  1. Authentication parameter — inject directly, cast to JwtAuthenticationToken
 *  2. @AuthenticationPrincipal Jwt — inject the raw Jwt object
 *  3. SecurityContextHolder.getContext().getAuthentication() — programmatic access
 *
 * The JwtAuthenticationToken carries:
 *  - getName()          → preferred_username (set by KeycloakJwtAuthenticationConverter)
 *  - getToken()         → raw Jwt with all claims
 *  - getAuthorities()   → merged ROLE_* + SCOPE_* authorities
 *
 * URL: /api/user/**  requires ROLE_user (set in SecurityConfig)
 */
@RestController
@RequestMapping("/api/user")
public class UserController {

    /**
     * GET /api/user/me — returns caller's identity + roles from JWT.
     *
     * Inject Authentication directly — Spring resolves it from SecurityContext.
     * Cast to JwtAuthenticationToken to access the underlying Jwt.
     */
    @GetMapping("/me")
    public UserInfoResponse getMyInfo(Authentication authentication) {
        JwtAuthenticationToken jwtAuth = (JwtAuthenticationToken) authentication;
        Jwt jwt = jwtAuth.getToken();

        List<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .sorted()
                .toList();

        return new UserInfoResponse(
                authentication.getName(),
                jwt.getSubject(),
                jwt.getClaimAsString("email"),
                authorities,
                jwt.getIssuedAt() != null ? jwt.getIssuedAt().toString() : null,
                jwt.getExpiresAt() != null ? jwt.getExpiresAt().toString() : null
        );
    }

    /**
     * GET /api/user/claims — returns ALL JWT claims (for debugging/learning).
     *
     * Production tip: never expose raw claims publicly — this endpoint
     * is gated to ROLE_user and is for educational purposes.
     */
    @GetMapping("/claims")
    public Map<String, Object> getClaims(Authentication authentication) {
        Jwt jwt = ((JwtAuthenticationToken) authentication).getToken();
        return jwt.getClaims();
    }

    /**
     * GET /api/user/roles — returns only the caller's role list.
     */
    @GetMapping("/roles")
    public List<String> getRoles(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .sorted()
                .toList();
    }
}
