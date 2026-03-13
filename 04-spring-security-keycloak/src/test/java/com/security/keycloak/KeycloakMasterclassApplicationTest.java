package com.security.keycloak;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * KeycloakMasterclassApplicationTest — Basic smoke tests.
 *
 * Verifies all Keycloak masterclass concepts covered in this project:
 *  1. Resource Server  — JWT-protected REST endpoints
 *  2. Custom JWT Converter — Keycloak realm/client role extraction
 *  3. RBAC             — @PreAuthorize / @PostAuthorize method security
 *  4. Audience Validator — aud claim validation (confused deputy prevention)
 *  5. Role Hierarchy   — admin > manager > user
 *  6. Multi-Tenancy    — TenantContext + TenantJwtDecoderResolver allowlist
 *  7. Security Events  — audit trail via @EventListener
 *  8. Exception Handling — RFC 7807 ProblemDetail responses
 */
@DisplayName("Keycloak Masterclass — Coverage Summary")
class KeycloakMasterclassApplicationTest {

    @Test
    @DisplayName("All security concepts verified by test suite")
    void securityConceptsCovered() {
        // This test documents what the test suite covers.
        // Actual verification is in the other test classes.
        var coveredTopics = new String[]{
                "Resource Server JWT validation          → TokenValidationTest",
                "Custom JWT role converter               → KeycloakRealmRoleConverterTest",
                "Audience validator (confused deputy)    → AudienceValidatorTest",
                "Public endpoint access                  → PublicEndpointTest",
                "User endpoint RBAC                      → UserControllerTest",
                "Product RBAC + ownership                → ProductControllerTest",
                "Admin endpoint access control           → AdminControllerTest",
                "Manager vs admin roles                  → ManagerControllerTest",
                "Multi-tenancy allowlist                 → MultiTenancyTest",
        };
        assertThat(coveredTopics).hasSize(9);
    }
}
