package com.security.keycloak.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * KeycloakJwtAuthenticationConverter — Concept: Custom JWT → GrantedAuthority Mapping
 *
 * By default, Spring Security reads authorities from the "scope" or "scp" claim.
 * Keycloak stores roles differently:
 *
 *   Realm roles  (global, across all clients in the realm):
 *     token.realm_access.roles = ["user", "manager", "admin", "offline_access"]
 *
 *   Client roles (scoped to a specific client, e.g. "my-app"):
 *     token.resource_access.my-app.roles = ["product:read", "order:write"]
 *
 * This converter merges BOTH into Spring Security GrantedAuthority list:
 *   realm role "admin"         → ROLE_admin       (matches hasRole("admin"))
 *   client role "product:read" → ROLE_product:read
 *   scope "openid"             → SCOPE_openid     (from default JwtGrantedAuthoritiesConverter)
 *
 * Why ROLE_ prefix?
 *   Spring Security's hasRole("admin") checks for authority "ROLE_admin".
 *   hasAuthority("ROLE_admin") is equivalent but more explicit.
 *   We prepend "ROLE_" to all Keycloak roles to align with Spring convention.
 *
 * Token structure reference:
 * {
 *   "realm_access": {
 *     "roles": ["default-roles-masterclass", "user", "offline_access", "uma_authorization"]
 *   },
 *   "resource_access": {
 *     "masterclass-client": {
 *       "roles": ["product:read", "order:write"]
 *     },
 *     "account": {
 *       "roles": ["manage-account", "view-profile"]
 *     }
 *   },
 *   "scope": "openid email profile",
 *   "preferred_username": "alice"
 * }
 */
@Component
public class KeycloakJwtAuthenticationConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    private final KeycloakRealmRoleConverter realmRoleConverter;
    private final JwtGrantedAuthoritiesConverter scopeConverter;

    public KeycloakJwtAuthenticationConverter(KeycloakRealmRoleConverter realmRoleConverter) {
        this.realmRoleConverter = realmRoleConverter;
        this.scopeConverter = new JwtGrantedAuthoritiesConverter();
    }

    /**
     * Merge scope-based authorities + Keycloak realm/client roles into one set.
     * Returns a JwtAuthenticationToken with the merged authority list.
     */
    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new HashSet<>();

        // 1. Standard scope-based authorities: SCOPE_openid, SCOPE_email, etc.
        Collection<GrantedAuthority> scopeAuthorities = scopeConverter.convert(jwt);
        if (scopeAuthorities != null) {
            authorities.addAll(scopeAuthorities);
        }

        // 2. Keycloak realm roles + client roles → ROLE_<roleName>
        authorities.addAll(realmRoleConverter.convert(jwt));

        return new JwtAuthenticationToken(jwt, authorities, extractUsername(jwt));
    }

    /**
     * Extract the principal name. Keycloak sets "preferred_username" (e.g. "alice"),
     * falling back to "sub" (UUID) if absent.
     */
    private String extractUsername(Jwt jwt) {
        String username = jwt.getClaimAsString("preferred_username");
        return (username != null && !username.isBlank()) ? username : jwt.getSubject();
    }
}
