package com.multitenancy.context;

/**
 * Holds the current tenant identifier in a ThreadLocal.
 *
 * Every incoming request sets a tenant via TenantInterceptor (from X-Tenant-ID header),
 * and this context is cleared at the end of the request.
 *
 * All repository queries automatically filter by the tenant stored here when
 * used with @Filter or discriminator-column approach.
 */
public final class TenantContext {

    private static final ThreadLocal<String> CURRENT_TENANT = new InheritableThreadLocal<>();

    private TenantContext() {}

    public static void setTenantId(String tenantId) {
        CURRENT_TENANT.set(tenantId);
    }

    public static String getTenantId() {
        return CURRENT_TENANT.get();
    }

    public static void clear() {
        CURRENT_TENANT.remove();
    }

    public static boolean hasTenant() {
        return CURRENT_TENANT.get() != null;
    }
}
