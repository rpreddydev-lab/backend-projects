package com.aop.aspect;

/**
 * UserContext — ThreadLocal holder for the current user name and role.
 *
 * AuditAspect and SecurityAspect read from this context to determine
 * who is performing an action and whether they are authorized.
 *
 * In a real application this would be populated from a Spring Security
 * SecurityContextHolder or a JWT filter.  Here we set it manually
 * via controllers / tests to keep the demo self-contained.
 */
public class UserContext {

    private static final ThreadLocal<String> CURRENT_USER =
            ThreadLocal.withInitial(() -> "anonymous");

    private static final ThreadLocal<String> CURRENT_ROLE =
            ThreadLocal.withInitial(() -> "USER");

    // ---------------------------------------------------------------
    // Setters
    // ---------------------------------------------------------------

    public static void setUser(String username, String role) {
        CURRENT_USER.set(username == null ? "anonymous" : username);
        CURRENT_ROLE.set(role == null ? "USER" : role.toUpperCase());
    }

    public static void setUser(String username) {
        CURRENT_USER.set(username == null ? "anonymous" : username);
    }

    public static void setRole(String role) {
        CURRENT_ROLE.set(role == null ? "USER" : role.toUpperCase());
    }

    // ---------------------------------------------------------------
    // Getters
    // ---------------------------------------------------------------

    public static String getCurrentUser() {
        return CURRENT_USER.get();
    }

    public static String getCurrentRole() {
        return CURRENT_ROLE.get();
    }

    // ---------------------------------------------------------------
    // Clean-up — call in a finally block or a servlet filter
    // ---------------------------------------------------------------

    public static void clear() {
        CURRENT_USER.remove();
        CURRENT_ROLE.remove();
    }
}
