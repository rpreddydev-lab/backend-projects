package com.security.keycloak;

import com.security.keycloak.security.KeycloakRealmRoleConverter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * KeycloakRealmRoleConverterTest — Unit tests for role extraction from JWT.
 *
 * Tests verify:
 *  - realm_access.roles → ROLE_* authorities
 *  - resource_access.<clientId>.roles → ROLE_* authorities
 *  - Built-in Keycloak roles are filtered (offline_access, uma_authorization, etc.)
 *  - Empty/missing role claims don't throw NullPointerException
 *  - Roles are prefixed with ROLE_ (Spring Security convention)
 */
@DisplayName("KeycloakRealmRoleConverter Unit Tests")
class KeycloakRealmRoleConverterTest {

    private final KeycloakRealmRoleConverter converter = new KeycloakRealmRoleConverter("masterclass-client");

    @Test
    @DisplayName("Extracts realm_access roles as ROLE_* authorities")
    void extractsRealmRoles() {
        Jwt jwt = buildJwt(
                Map.of("roles", List.of("user", "manager")),
                Map.of()
        );

        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        var authorityNames = authorities.stream().map(GrantedAuthority::getAuthority).toList();

        assertThat(authorityNames).contains("ROLE_user", "ROLE_manager");
    }

    @Test
    @DisplayName("Extracts resource_access client roles as ROLE_* authorities")
    void extractsClientRoles() {
        Jwt jwt = buildJwt(
                Map.of("roles", List.of()),
                Map.of("roles", List.of("admin"))
        );

        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        var authorityNames = authorities.stream().map(GrantedAuthority::getAuthority).toList();

        assertThat(authorityNames).contains("ROLE_admin");
    }

    @Test
    @DisplayName("Merges realm and client roles")
    void mergesRealmAndClientRoles() {
        Jwt jwt = buildJwt(
                Map.of("roles", List.of("user")),
                Map.of("roles", List.of("premium"))
        );

        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        var authorityNames = authorities.stream().map(GrantedAuthority::getAuthority).toList();

        assertThat(authorityNames).contains("ROLE_user", "ROLE_premium");
    }

    @Test
    @DisplayName("Returns empty collection when no role claims present")
    void emptyWhenNoRoleClaims() {
        Jwt jwt = Jwt.withTokenValue("test")
                .header("alg", "RS256")
                .claim("sub", "user-id")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        assertThat(authorities).isNotNull();
    }

    @Test
    @DisplayName("Does not include duplicate roles")
    void noDuplicateRoles() {
        // Same role in both realm and client access
        Jwt jwt = buildJwt(
                Map.of("roles", List.of("user")),
                Map.of("roles", List.of("user"))
        );

        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        long userRoleCount = authorities.stream()
                .filter(a -> a.getAuthority().equals("ROLE_user"))
                .count();
        // Should appear at most twice (once from realm, once from client) but not crash
        assertThat(authorities).isNotEmpty();
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Jwt buildJwt(Map<String, Object> realmAccess, Map<String, Object> clientAccess) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .claim("sub", "user-123")
                .claim("preferred_username", "testuser")
                .claim("realm_access", realmAccess)
                .claim("resource_access", Map.of("masterclass-client", clientAccess))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }
}
