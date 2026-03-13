package com.security.keycloak.multitenancy;

import com.nimbusds.jose.util.IOUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TenantJwtDecoderResolver — Concept: Multi-Tenant JWT Decoder Registry
 *
 * In single-tenant mode, Spring Boot auto-configures ONE JwtDecoder pointed at
 * a single issuer URI. In multi-tenant mode we need a decoder per tenant because:
 *   - Each tenant has its own Keycloak realm
 *   - Each realm has different signing keys (JWKs)
 *   - Each realm has a different issuer URL
 *
 * Security concern: the issuer URL must NOT be blindly derived from the
 * "iss" claim in the JWT. An attacker could craft a token pointing at a
 * malicious OIDC server with valid signatures. Instead:
 *   - Maintain an allowlist of known tenant issuer URIs
 *   - Reject any issuer not in the allowlist
 *   - Only then build/retrieve a JwtDecoder for that issuer
 *
 * The JwtDecoder registry is a ConcurrentHashMap with lazy initialization:
 *   - First request for a tenant triggers OIDC discovery (network call)
 *   - Subsequent requests reuse the cached decoder
 *   - Thread-safe via computeIfAbsent
 *
 * Integration with Spring Security:
 *   - Implement AuthenticationManagerResolver<HttpServletRequest> to switch
 *     authentication managers per request (see SecurityConfig)
 *   - OR use JwtIssuerAuthenticationManagerResolver (Spring built-in)
 *     which does the same thing with its own allowlist
 */
@Component
public class TenantJwtDecoderResolver {

    private static final Logger log = LoggerFactory.getLogger(TenantJwtDecoderResolver.class);

    // Known tenant → issuer URI mapping (allowlist — read from config in production)
    private final Map<String, String> tenantIssuerMap;

    // Lazy-initialized decoder cache: issuerUri → JwtDecoder
    private final Map<String, JwtDecoder> decoderCache = new ConcurrentHashMap<>();

    public TenantJwtDecoderResolver(
            @Value("${app.multitenancy.tenants.masterclass:http://localhost:8080/realms/masterclass}")
            String masterclassIssuer,
            @Value("${app.multitenancy.tenants.tenant-a:http://localhost:8080/realms/tenant-a}")
            String tenantAIssuer) {

        // In production, load this from DB or config server
        // Key = realm/tenant name, Value = issuer URI (must match JWT "iss" claim exactly)
        tenantIssuerMap = Map.of(
                "masterclass", masterclassIssuer,
                "tenant-a",    tenantAIssuer
        );
        log.info("[MULTI-TENANT] Registered {} tenants: {}", tenantIssuerMap.size(), tenantIssuerMap.keySet());
    }

    /**
     * Resolve a JwtDecoder for a known tenant ID.
     *
     * @param tenantId the tenant ID (e.g., "masterclass", "tenant-a")
     * @return JwtDecoder for that tenant's issuer
     * @throws JwtException if tenant is unknown (security — prevents tenant spoofing)
     */
    public JwtDecoder resolve(String tenantId) {
        String issuerUri = tenantIssuerMap.get(tenantId);
        if (issuerUri == null) {
            log.warn("[MULTI-TENANT] Rejected unknown tenant: {}", tenantId);
            throw new JwtException("Unknown tenant: " + tenantId);
        }

        return decoderCache.computeIfAbsent(issuerUri, uri -> {
            log.info("[MULTI-TENANT] Creating JwtDecoder for tenant={}, issuer={}", tenantId, uri);
            // JwtDecoders.fromIssuerLocation() performs OIDC discovery
            // and creates a decoder with JWK Set URI from the discovery document
            return JwtDecoders.fromIssuerLocation(uri);
        });
    }

    /**
     * Resolve a JwtDecoder directly from an issuer URI.
     *
     * Security: validates that the issuerUri is in the allowlist before
     * creating/returning a decoder. Without this check, an attacker could
     * supply an arbitrary issuer URI.
     *
     * @param issuerUri the issuer URI from the JWT "iss" claim
     * @return JwtDecoder for this issuer
     * @throws JwtException if the issuer is not in the allowlist
     */
    public JwtDecoder resolveByIssuer(String issuerUri) {
        boolean isAllowed = tenantIssuerMap.containsValue(issuerUri);
        if (!isAllowed) {
            log.warn("[MULTI-TENANT] Rejected unknown issuer: {}", issuerUri);
            throw new JwtException("Issuer not in allowlist: " + issuerUri);
        }
        return decoderCache.computeIfAbsent(issuerUri, uri -> {
            log.info("[MULTI-TENANT] Creating JwtDecoder for issuer={}", uri);
            return JwtDecoders.fromIssuerLocation(uri);
        });
    }

    /** Check if a tenant is registered (useful in tests). */
    public boolean isKnownTenant(String tenantId) {
        return tenantIssuerMap.containsKey(tenantId);
    }

    /** Return all registered tenant IDs (for admin/monitoring). */
    public java.util.Set<String> getRegisteredTenants() {
        return tenantIssuerMap.keySet();
    }
}
