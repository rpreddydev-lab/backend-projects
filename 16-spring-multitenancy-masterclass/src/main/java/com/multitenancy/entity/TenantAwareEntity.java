package com.multitenancy.entity;

import jakarta.persistence.*;

/**
 * Base class for all tenant-scoped entities.
 *
 * Uses row-level (discriminator column) multi-tenancy strategy:
 * every table has a "tenant_id" column and all queries must filter by it.
 *
 * JPA @Filter + @FilterDef is the Hibernate way to automatically add
 * WHERE tenant_id = :tenantId to every query.
 */
@MappedSuperclass
public abstract class TenantAwareEntity {

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }
}
