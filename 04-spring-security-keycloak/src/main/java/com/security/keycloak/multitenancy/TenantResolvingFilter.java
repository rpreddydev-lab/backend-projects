package com.security.keycloak.multitenancy;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * TenantResolvingFilter — Concept: Multi-Tenant Tenant Extraction from JWT
 *
 * Runs after Spring Security's JWT authentication filter. By this point,
 * the SecurityContext is populated and the JWT is validated.
 *
 * Tenant resolution strategies (in order of preference):
 *
 *  1. Custom "tenant" claim in JWT:
 *       token.claims.tenant = "acme-corp"
 *       → Add a custom claim mapper in Keycloak client scope
 *
 *  2. Issuer-based resolution:
 *       token.iss = "http://keycloak:8080/realms/acme-corp"
 *       → Extract realm name from issuer URL (last path segment)
 *
 *  3. HTTP header (X-Tenant-ID):
 *       Less secure — client-supplied, not cryptographically bound to token
 *       Only use if the header is set by a trusted gateway that verified the tenant
 *
 * This filter uses strategy 1 with fallback to strategy 2.
 *
 * Filter order: must run AFTER JwtAuthenticationFilter (Spring Security filters)
 * but BEFORE business filters. Since we extend OncePerRequestFilter and register
 * as a @Component, Spring adds it after the security filter chain.
 */
@Component
public class TenantResolvingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TenantResolvingFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {
        try {
            resolveTenant();
            chain.doFilter(request, response);
        } finally {
            // CRITICAL: always clear to prevent tenant leakage to next request
            // that reuses this thread
            TenantContext.clear();
        }
    }

    private void resolveTenant() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwtAuth)) {
            return; // unauthenticated or not JWT
        }

        var jwt = jwtAuth.getToken();

        // Strategy 1: explicit "tenant" claim
        String tenantFromClaim = jwt.getClaimAsString("tenant");
        if (tenantFromClaim != null && !tenantFromClaim.isBlank()) {
            TenantContext.set(tenantFromClaim);
            log.debug("[TENANT] Resolved from claim: {}", tenantFromClaim);
            return;
        }

        // Strategy 2: extract realm from issuer URL
        // e.g. "http://keycloak:8080/realms/acme-corp" → "acme-corp"
        String issuer = jwt.getIssuer() != null ? jwt.getIssuer().toString() : null;
        if (issuer != null) {
            String tenantFromIssuer = extractRealmFromIssuer(issuer);
            if (tenantFromIssuer != null) {
                TenantContext.set(tenantFromIssuer);
                log.debug("[TENANT] Resolved from issuer: {}", tenantFromIssuer);
                return;
            }
        }

        log.debug("[TENANT] Could not resolve tenant for principal={}", jwtAuth.getName());
    }

    /**
     * Extract realm name from Keycloak issuer URL.
     * Format: http(s)://host/realms/<realmName>
     */
    private String extractRealmFromIssuer(String issuerUrl) {
        int realmsIdx = issuerUrl.lastIndexOf("/realms/");
        if (realmsIdx >= 0) {
            String afterRealms = issuerUrl.substring(realmsIdx + "/realms/".length());
            int slash = afterRealms.indexOf('/');
            return slash >= 0 ? afterRealms.substring(0, slash) : afterRealms;
        }
        return null;
    }

    /** Skip this filter for unauthenticated public endpoints. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/public/") || path.startsWith("/actuator/health");
    }
}
