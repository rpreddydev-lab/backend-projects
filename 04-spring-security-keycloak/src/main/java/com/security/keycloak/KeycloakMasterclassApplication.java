package com.security.keycloak;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Spring Security + Keycloak Masterclass
 *
 * Topics covered:
 *
 *  1. OAuth2 Resource Server
 *     - JWT Bearer token validation via Keycloak JWKS endpoint
 *     - Stateless authentication (no server-side session)
 *     - JwtDecoder auto-configured via spring.security.oauth2.resourceserver.jwt.issuer-uri
 *
 *  2. Custom JWT Converter
 *     - Extract Keycloak realm roles from token.realm_access.roles
 *     - Extract Keycloak client roles from token.resource_access.<client>.roles
 *     - Map to Spring Security GrantedAuthority (ROLE_ prefix)
 *
 *  3. Role-Based Access Control (RBAC)
 *     - URL-level: HttpSecurity.authorizeHttpRequests() rules
 *     - Method-level: @PreAuthorize, @PostAuthorize, @Secured
 *     - Dynamic permission checking with SpEL expressions
 *
 *  4. Multi-Tenancy
 *     - Tenant resolved from JWT issuer claim
 *     - Per-tenant JwtDecoder registry (issuer → decoder map)
 *     - Tenant context propagation via ThreadLocal
 *
 *  5. Security Events & Audit
 *     - AuthenticationSuccessEvent, AuthenticationFailureEvent
 *     - Audit trail stored to H2 (AuditEvent entity)
 *     - Security headers (HSTS, CSP, X-Frame-Options)
 *
 *  6. Service-to-Service (Client Credentials)
 *     - WebClient + OAuth2 client credentials grant
 *     - Token refresh handled by Spring OAuth2 client filter
 *
 *  7. Token Introspection (Opaque tokens)
 *     - OpaqueTokenIntrospector wired to Keycloak's introspection endpoint
 *     - Comparison: JWT (local validation) vs opaque (remote call per request)
 *
 *  8. Testcontainers Integration Tests
 *     - Real Keycloak container via dasniko/testcontainers-keycloak
 *     - Keycloak Admin Client: create realm, clients, users, roles programmatically
 *     - Obtain real tokens via Resource Owner Password Grant (test-only)
 *     - REST Assured: test all protected endpoints end-to-end
 */
@SpringBootApplication
@EnableAsync
public class KeycloakMasterclassApplication {

    public static void main(String[] args) {
        SpringApplication.run(KeycloakMasterclassApplication.class, args);
    }
}
