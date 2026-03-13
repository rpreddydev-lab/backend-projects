package com.oauth2.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Provides a mock {@link JwtDecoder} for tests.
 *
 * <p>Replaces the real decoder (which would call a live Keycloak JWKS endpoint)
 * with one that returns a predictable {@link Jwt} object. The JWT subject and
 * scopes are baked in; tests use {@code SecurityMockMvcRequestPostProcessors.jwt()}
 * to customise per-test claims.</p>
 */
@TestConfiguration
public class TestSecurityConfig {

    @Bean
    @Primary
    public JwtDecoder jwtDecoder() {
        // Returns a fixed Jwt regardless of the token string.
        // Individual tests override claims via jwt() post-processor.
        return token -> Jwt.withTokenValue(token)
                .header("alg", "none")
                .subject("test-user")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claim("scope", "articles:read articles:write")
                .claims(c -> c.putAll(Map.of(
                        "roles", List.of("ROLE_USER"),
                        "email", "test@example.com"
                )))
                .build();
    }
}
