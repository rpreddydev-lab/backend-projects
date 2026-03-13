package com.security.keycloak.dto;

import java.util.List;

/**
 * UserInfoResponse — DTO for /api/user/me endpoint.
 *
 * Returns a safe, curated view of the JWT principal.
 * Never expose raw JWT claims (may include sensitive or large claims).
 */
public record UserInfoResponse(
        String username,
        String userId,
        String email,
        List<String> authorities,
        String issuedAt,
        String expiresAt
) {}
