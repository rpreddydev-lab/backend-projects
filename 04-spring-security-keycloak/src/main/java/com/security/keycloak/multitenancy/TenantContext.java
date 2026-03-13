package com.security.keycloak.multitenancy;

/**
 * TenantContext — Concept: Thread-Local Tenant Isolation
 *
 * In a multi-tenant setup, each request belongs to a specific tenant
 * (identified by the JWT issuer claim or a custom "tenant" claim).
 * The tenant ID is stored in a ThreadLocal so it flows through the
 * call stack without being passed explicitly to every method.
 *
 * Lifecycle:
 *  1. TenantResolvingFilter sets tenant ID from JWT before request processing
 *  2. Business code calls TenantContext.get() when needed
 *  3. Filter clears TenantContext.clear() in finally block to prevent leaks
 *     (essential in thread pool environments — threads are reused)
 *
 * Example issuers → tenants:
 *   http://keycloak:8080/realms/tenant-a → "tenant-a"
 *   http://keycloak:8080/realms/tenant-b → "tenant-b"
 */
public class TenantContext {

    private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();

    private TenantContext() {}

    public static void set(String tenantId) {
        CURRENT_TENANT.set(tenantId);
    }

    public static String get() {
        return CURRENT_TENANT.get();
    }

    public static void clear() {
        CURRENT_TENANT.remove();   // Use remove(), not set(null), to prevent memory leaks
    }

    public static boolean isSet() {
        return CURRENT_TENANT.get() != null;
    }
}
