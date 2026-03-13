package com.security.keycloak.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import org.springframework.beans.factory.annotation.Autowired;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * KeycloakRealmRoleConverter — Concept: Extracting Roles from Keycloak JWT Claims
 *
 * Keycloak embeds role information in two distinct JWT claim paths:
 *
 *  1. Realm roles  — apply globally across the realm:
 *       claim path: realm_access.roles  (List<String>)
 *
 *  2. Client roles — apply to a specific client (resource server):
 *       claim path: resource_access.<clientId>.roles  (List<String>)
 *
 * Both are mapped to Spring GrantedAuthority with "ROLE_" prefix.
 *
 * Example JWT payload:
 * {
 *   "realm_access": { "roles": ["user", "manager"] },
 *   "resource_access": {
 *     "masterclass-client": { "roles": ["product:read", "order:write"] }
 *   }
 * }
 *
 * → Authorities produced:
 *     ROLE_user, ROLE_manager, ROLE_product:read, ROLE_order:write
 *
 * Built-in Keycloak roles to filter out:
 *   "default-roles-<realm>", "offline_access", "uma_authorization"
 *   These are infrastructure roles, not application roles.
 *   Set app.security.filter-builtin-roles=false to include them.
 */
@Component
public class KeycloakRealmRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    private static final String REALM_ACCESS_CLAIM    = "realm_access";
    private static final String RESOURCE_ACCESS_CLAIM = "resource_access";
    private static final String ROLES_CLAIM           = "roles";
    private static final String ROLE_PREFIX           = "ROLE_";

    /** Built-in Keycloak roles that are not application roles */
    private static final Set<String> BUILTIN_ROLES = Set.of(
            "offline_access", "uma_authorization", "account"
    );

    private final String clientId;
    private final boolean filterBuiltinRoles;

    /** Spring-managed constructor — @Value resolved by Spring. */
    @Autowired
    public KeycloakRealmRoleConverter(
            @Value("${app.security.keycloak.client-id:masterclass-client}") String clientId,
            @Value("${app.security.filter-builtin-roles:true}") boolean filterBuiltinRoles) {
        this.clientId = clientId;
        this.filterBuiltinRoles = filterBuiltinRoles;
    }

    /** Convenience constructor for unit tests without a Spring context. */
    public KeycloakRealmRoleConverter(String clientId) {
        this(clientId, true);
    }

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        return Stream.concat(
                extractRealmRoles(jwt).stream(),
                extractClientRoles(jwt).stream()
        ).collect(Collectors.toSet());
    }

    /**
     * Extract realm-level roles from token.realm_access.roles.
     * These roles are global to the Keycloak realm.
     */
    @SuppressWarnings("unchecked")
    private Collection<GrantedAuthority> extractRealmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap(REALM_ACCESS_CLAIM);
        if (realmAccess == null || !realmAccess.containsKey(ROLES_CLAIM)) {
            return Collections.emptyList();
        }

        List<String> roles = (List<String>) realmAccess.get(ROLES_CLAIM);
        return roles.stream()
                .filter(role -> !filterBuiltinRoles || !isBuiltinRole(role))
                .map(role -> new SimpleGrantedAuthority(ROLE_PREFIX + role))
                .collect(Collectors.toList());
    }

    /**
     * Extract client-specific roles from token.resource_access.<clientId>.roles.
     * These roles are scoped to the specific client (resource server).
     */
    @SuppressWarnings("unchecked")
    private Collection<GrantedAuthority> extractClientRoles(Jwt jwt) {
        Map<String, Object> resourceAccess = jwt.getClaimAsMap(RESOURCE_ACCESS_CLAIM);
        if (resourceAccess == null || !resourceAccess.containsKey(clientId)) {
            return Collections.emptyList();
        }

        Map<String, Object> clientAccess = (Map<String, Object>) resourceAccess.get(clientId);
        if (clientAccess == null || !clientAccess.containsKey(ROLES_CLAIM)) {
            return Collections.emptyList();
        }

        List<String> roles = (List<String>) clientAccess.get(ROLES_CLAIM);
        return roles.stream()
                .map(role -> new SimpleGrantedAuthority(ROLE_PREFIX + role))
                .collect(Collectors.toList());
    }

    /** Returns true for built-in Keycloak infrastructure roles. */
    private boolean isBuiltinRole(String role) {
        // Matches "offline_access", "uma_authorization", and "default-roles-<realm>"
        return BUILTIN_ROLES.contains(role) || role.startsWith("default-roles-");
    }
}
