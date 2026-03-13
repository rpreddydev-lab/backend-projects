package com.oauth2.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * OAuth2 Resource Server Security Configuration.
 *
 * <p>Key concepts demonstrated:</p>
 * <ul>
 *   <li>Stateless JWT-based authentication (no sessions)</li>
 *   <li>Scope-based authorization: {@code SCOPE_articles:read}, {@code SCOPE_articles:write}</li>
 *   <li>Public vs protected endpoints</li>
 *   <li>JWT bearer token validation via {@code oauth2ResourceServer().jwt()}</li>
 * </ul>
 *
 * <p>How it works:</p>
 * <pre>
 *   Client → GET /api/articles/my
 *     with Authorization: Bearer &lt;JWT&gt;
 *        ↓
 *   JwtDecoder validates signature against JWKS endpoint (issuer-uri)
 *        ↓
 *   JWT claims converted to Authentication (subject, scopes, roles)
 *        ↓
 *   SecurityFilterChain checks hasAuthority("SCOPE_articles:read")
 * </pre>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                // Protected: /my MUST come before the {id} wildcard
                .requestMatchers(HttpMethod.GET, "/api/articles/my").hasAuthority("SCOPE_articles:read")
                // Public: read all articles without a token
                .requestMatchers(HttpMethod.GET, "/api/articles", "/api/articles/{id}").permitAll()
                // Requires scope articles:write to create, update, delete
                .requestMatchers(HttpMethod.POST, "/api/articles").hasAuthority("SCOPE_articles:write")
                .requestMatchers(HttpMethod.PUT, "/api/articles/**").hasAuthority("SCOPE_articles:write")
                .requestMatchers(HttpMethod.DELETE, "/api/articles/**").hasAuthority("SCOPE_articles:write")
                // Actuator health is public
                .requestMatchers("/actuator/**").permitAll()
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> {}) // JwtDecoder bean auto-configured from issuer-uri or JwkSetUri
            );
        return http.build();
    }
}
