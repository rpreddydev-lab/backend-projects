package com.security.keycloak;

import com.security.keycloak.multitenancy.TenantContext;
import com.security.keycloak.multitenancy.TenantJwtDecoderResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MultiTenancyTest — Unit tests for multi-tenancy components.
 *
 * Tests TenantContext (ThreadLocal isolation) and TenantJwtDecoderResolver
 * (allowlist enforcement) without requiring a Spring context or Keycloak.
 *
 * Key multi-tenancy security property tested:
 *   "An unknown/unlisted tenant MUST be rejected — never lazily create decoders
 *    for arbitrary issuers from JWT claims" (prevents confused deputy/token injection)
 */
@DisplayName("Multi-Tenancy Unit Tests")
class MultiTenancyTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    // -----------------------------------------------------------------------
    // TenantContext tests
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("TenantContext set and get returns correct tenant ID")
    void tenantContext_setAndGet() {
        TenantContext.set("tenant-a");
        assertThat(TenantContext.get()).isEqualTo("tenant-a");
        assertThat(TenantContext.isSet()).isTrue();
    }

    @Test
    @DisplayName("TenantContext clear removes tenant ID")
    void tenantContext_clearRemovesTenant() {
        TenantContext.set("tenant-a");
        TenantContext.clear();
        assertThat(TenantContext.get()).isNull();
        assertThat(TenantContext.isSet()).isFalse();
    }

    @Test
    @DisplayName("TenantContext is null initially")
    void tenantContext_initiallyNull() {
        assertThat(TenantContext.get()).isNull();
        assertThat(TenantContext.isSet()).isFalse();
    }

    @Test
    @DisplayName("TenantContext is thread-isolated (basic check)")
    void tenantContext_threadIsolation() throws InterruptedException {
        TenantContext.set("main-thread-tenant");

        String[] threadTenantHolder = {null};
        Thread t = new Thread(() -> {
            // Different thread should see null (not inherited from parent)
            threadTenantHolder[0] = TenantContext.get();
        });
        t.start();
        t.join();

        // The new thread should NOT see the main thread's tenant
        assertThat(threadTenantHolder[0]).isNull();
        // Main thread still has its tenant
        assertThat(TenantContext.get()).isEqualTo("main-thread-tenant");
    }

    // -----------------------------------------------------------------------
    // TenantJwtDecoderResolver tests (allowlist enforcement)
    // Note: We only test allowlist logic here — actual JwtDecoder creation
    // requires a running OIDC server, so that's covered in integration tests.
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("TenantJwtDecoderResolver knows registered tenants")
    void resolver_knowsRegisteredTenants() {
        var resolver = new TenantJwtDecoderResolver(
                "http://keycloak/realms/masterclass",
                "http://keycloak/realms/tenant-a"
        );

        assertThat(resolver.isKnownTenant("masterclass")).isTrue();
        assertThat(resolver.isKnownTenant("tenant-a")).isTrue();
    }

    @Test
    @DisplayName("TenantJwtDecoderResolver rejects unknown tenants")
    void resolver_rejectsUnknownTenant() {
        var resolver = new TenantJwtDecoderResolver(
                "http://keycloak/realms/masterclass",
                "http://keycloak/realms/tenant-a"
        );

        assertThatThrownBy(() -> resolver.resolve("evil-tenant"))
                .isInstanceOf(JwtException.class)
                .hasMessageContaining("evil-tenant");
    }

    @Test
    @DisplayName("TenantJwtDecoderResolver rejects unknown issuers")
    void resolver_rejectsUnknownIssuer() {
        var resolver = new TenantJwtDecoderResolver(
                "http://keycloak/realms/masterclass",
                "http://keycloak/realms/tenant-a"
        );

        assertThatThrownBy(() -> resolver.resolveByIssuer("http://malicious.example.com/realms/hack"))
                .isInstanceOf(JwtException.class)
                .hasMessageContaining("Issuer not in allowlist");
    }

    @Test
    @DisplayName("TenantJwtDecoderResolver lists all registered tenants")
    void resolver_listsRegisteredTenants() {
        var resolver = new TenantJwtDecoderResolver(
                "http://keycloak/realms/masterclass",
                "http://keycloak/realms/tenant-a"
        );

        assertThat(resolver.getRegisteredTenants()).containsExactlyInAnyOrder("masterclass", "tenant-a");
    }
}
