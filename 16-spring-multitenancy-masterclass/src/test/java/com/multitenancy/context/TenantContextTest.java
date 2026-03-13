package com.multitenancy.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TenantContextTest {

    @AfterEach
    void clearContext() {
        TenantContext.clear();
    }

    @Test
    void setAndGet_returnsSameTenant() {
        TenantContext.setTenantId("acme");
        assertThat(TenantContext.getTenantId()).isEqualTo("acme");
    }

    @Test
    void clear_removesCurrentTenant() {
        TenantContext.setTenantId("acme");
        TenantContext.clear();
        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    void hasTenant_trueWhenSet() {
        TenantContext.setTenantId("acme");
        assertThat(TenantContext.hasTenant()).isTrue();
    }

    @Test
    void hasTenant_falseWhenEmpty() {
        assertThat(TenantContext.hasTenant()).isFalse();
    }

    @Test
    void overwrite_updatesCurrentTenant() {
        TenantContext.setTenantId("acme");
        TenantContext.setTenantId("globex");
        assertThat(TenantContext.getTenantId()).isEqualTo("globex");
    }
}
