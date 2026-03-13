package com.security.keycloak.config;

import com.security.keycloak.security.KeycloakJwtAuthenticationConverter;
import com.security.keycloak.security.KeycloakRealmRoleConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

/**
 * SecurityConfig — Concept: Spring Security OAuth2 Resource Server Configuration
 *
 * This is the central security configuration. It wires:
 *
 *  1. Stateless session management (STATELESS) — no HttpSession, each request
 *     must carry a valid Bearer token. This is the correct model for REST APIs.
 *
 *  2. JWT Resource Server — Spring validates the token signature against
 *     Keycloak's JWKS endpoint, checks expiry, issuer, and audience.
 *
 *  3. URL-level authorization rules — coarse-grained access control.
 *     Fine-grained control is done at the method level with @PreAuthorize.
 *
 *  4. Security headers — defense-in-depth HTTP headers (HSTS, CSP, etc.)
 *
 * Authorization rule evaluation order:
 *  Rules are evaluated top-to-bottom; FIRST matching rule wins.
 *  Always put more specific rules before broader ones.
 *
 * Roles vs Authorities in Spring Security:
 *  - ROLE_ADMIN  → hasRole("ADMIN")        (Spring auto-prepends "ROLE_")
 *  - SCOPE_read  → hasAuthority("SCOPE_read")
 *  Keycloak realm roles are mapped to ROLE_<roleName> by KeycloakJwtAuthenticationConverter.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true, securedEnabled = true)
public class SecurityConfig {

    private final KeycloakJwtAuthenticationConverter keycloakJwtAuthenticationConverter;

    public SecurityConfig(KeycloakJwtAuthenticationConverter keycloakJwtAuthenticationConverter) {
        this.keycloakJwtAuthenticationConverter = keycloakJwtAuthenticationConverter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // ── Session ───────────────────────────────────────────────────
            // STATELESS: Spring never creates an HttpSession for auth state.
            // Each request is independently authenticated via JWT.
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // ── CSRF ──────────────────────────────────────────────────────
            // CSRF protection is not needed for stateless REST APIs.
            // Reason: CSRF attacks rely on session cookies; Bearer tokens
            // in the Authorization header are not sent automatically by browsers.
            .csrf(AbstractHttpConfigurer::disable)

            // ── Authorization rules ───────────────────────────────────────
            .authorizeHttpRequests(auth -> auth
                // Public endpoints — no token required
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                .requestMatchers("/api/public/**").permitAll()
                .requestMatchers("/error").permitAll()

                // Read-only endpoints — any authenticated user
                .requestMatchers(HttpMethod.GET, "/api/products/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/orders/**").authenticated()

                // User endpoints — ROLE_user or higher
                .requestMatchers("/api/user/**").hasRole("user")

                // Manager endpoints — ROLE_manager or ROLE_admin (fine-grained via @PreAuthorize)
                .requestMatchers("/api/manager/**").hasAnyRole("manager", "admin")

                // Admin endpoints — ROLE_admin
                .requestMatchers("/api/admin/**").hasRole("admin")
                .requestMatchers("/actuator/**").hasRole("admin")

                // Everything else requires authentication
                .anyRequest().authenticated()
            )

            // ── OAuth2 Resource Server (JWT) ──────────────────────────────
            // Spring validates JWT signature, expiry, and issuer automatically.
            // The JwtAuthenticationConverter extracts roles from Keycloak claims.
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt
                    .jwtAuthenticationConverter(keycloakJwtAuthenticationConverter)))

            // ── Security Headers ──────────────────────────────────────────
            // Defense-in-depth HTTP headers for browser clients.
            .headers(headers -> headers
                // HTTP Strict Transport Security: force HTTPS for 1 year
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(31536000))
                // Content Security Policy: restrict resource loading
                .contentSecurityPolicy(csp -> csp
                    .policyDirectives("default-src 'self'; frame-ancestors 'none'"))
                // Referrer Policy: don't leak full URL in Referer header
                .referrerPolicy(referrer -> referrer
                    .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                // X-Frame-Options: prevent clickjacking
                .frameOptions(frame -> frame.deny())
            );

        return http.build();
    }
}
