package com.security.keycloak.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;

/**
 * RoleHierarchyConfig — Concept: Role Hierarchy
 *
 * By default, Spring Security treats roles as flat (no inheritance).
 * ROLE_admin does NOT automatically imply ROLE_manager or ROLE_user.
 *
 * RoleHierarchy lets you define: "ROLE_admin > ROLE_manager > ROLE_user"
 * meaning: any check for ROLE_user also passes for admins and managers.
 *
 * Without hierarchy:
 *   @PreAuthorize("hasRole('user')") → fails for an admin who only has ROLE_admin
 *   → You'd need to assign all three roles in Keycloak OR use hasAnyRole(...)
 *
 * With hierarchy:
 *   @PreAuthorize("hasRole('user')") → passes for users, managers, and admins
 *   @PreAuthorize("hasRole('manager')") → passes for managers and admins only
 *   @PreAuthorize("hasRole('admin')") → passes for admins only
 *
 * Two approaches to role hierarchy in Keycloak + Spring:
 *
 *  Option A (Keycloak composite roles):
 *    In Keycloak, make "manager" a composite of "user",
 *    and "admin" a composite of "manager".
 *    All inherited roles appear in the token automatically.
 *    → Pro: hierarchy enforced at token issuance, no Spring config needed
 *    → Con: harder to manage at scale, roles pollute the token
 *
 *  Option B (Spring RoleHierarchy):
 *    Configure hierarchy in Spring, keep Keycloak roles simple.
 *    → Pro: managed in code, testable
 *    → Con: hierarchy only applies within this service
 *
 * This project uses Option B for demonstration.
 */
@Configuration
public class RoleHierarchyConfig {

    @Bean
    public RoleHierarchy roleHierarchy() {
        // Format: PARENT > CHILD means PARENT has all permissions of CHILD
        // RoleHierarchyImpl.fromHierarchy() was added in Spring Security 6.3;
        // for Spring Security 6.x (Boot 3.2.x) use the withRoleHierarchy builder.
        RoleHierarchyImpl hierarchy = new RoleHierarchyImpl();
        hierarchy.setHierarchy(
                "ROLE_admin > ROLE_manager\n" +
                "ROLE_manager > ROLE_user"
        );
        return hierarchy;
    }
}
