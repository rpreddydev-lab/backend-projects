package com.security.config;

import com.security.filter.JwtAuditFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Resource Server configuration — protects the REST API with JWT.
 *
 * Demonstrates:
 * - Stateless session (no cookies, pure JWT)
 * - Scope-based authorization: "read" scope → GET, "write" scope → POST/PUT/DELETE
 * - JwtAuditFilter logs every authenticated request
 * - Public endpoints: /actuator/health, /api/auth/**
 */
@Configuration
@EnableWebSecurity
public class ResourceServerConfig {

    private final JwtAuditFilter jwtAuditFilter;

    public ResourceServerConfig(JwtAuditFilter jwtAuditFilter) {
        this.jwtAuditFilter = jwtAuditFilter;
    }

    @Bean
    @Order(2)
    public SecurityFilterChain resourceServerFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Public
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                // Scope-based: read for GET, write for mutations
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/users/**")
                    .hasAnyAuthority("SCOPE_read", "ROLE_ADMIN", "ROLE_USER")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/users/**")
                    .hasAnyAuthority("SCOPE_write", "ROLE_ADMIN")
                .requestMatchers(org.springframework.http.HttpMethod.PUT, "/api/users/**")
                    .hasAnyAuthority("SCOPE_write", "ROLE_ADMIN")
                .requestMatchers(org.springframework.http.HttpMethod.DELETE, "/api/users/**")
                    .hasAuthority("ROLE_ADMIN")
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(rs -> rs
                .jwt(jwt -> jwt.jwtAuthenticationConverter(new CustomJwtAuthenticationConverter()))
            )
            .addFilterBefore(jwtAuditFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * Default (form login) security chain — handles the /login page
     * used by the Authorization Code flow redirect.
     */
    @Bean
    @Order(3)
    public SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/error", "/actuator/**").permitAll()
                .anyRequest().authenticated()
            )
            .formLogin(form -> form.loginPage("/login").permitAll())
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
