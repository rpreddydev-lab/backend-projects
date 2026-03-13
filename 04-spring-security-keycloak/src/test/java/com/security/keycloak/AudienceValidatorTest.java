package com.security.keycloak;

import com.security.keycloak.security.AudienceValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AudienceValidatorTest — Unit tests for AudienceValidator.
 *
 * These are pure unit tests — no Spring context, no Keycloak container.
 * Tests the AudienceValidator logic directly with crafted Jwt objects.
 *
 * AudienceValidator addresses the "confused deputy" problem:
 *   - Service A issues tokens for audience "service-a"
 *   - If Service B doesn't check audience, tokens meant for Service A
 *     could be replayed at Service B
 *   - AudienceValidator prevents this by rejecting tokens without the
 *     expected audience in the "aud" claim
 */
@DisplayName("AudienceValidator Unit Tests")
class AudienceValidatorTest {

    private static final String EXPECTED_AUDIENCE = "masterclass-client";

    private final AudienceValidator validator = new AudienceValidator(EXPECTED_AUDIENCE);

    @Test
    @DisplayName("Token with correct audience passes validation")
    void tokenWithCorrectAudience_passes() {
        Jwt jwt = buildJwt(List.of(EXPECTED_AUDIENCE));
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    @DisplayName("Token with multiple audiences including correct one passes validation")
    void tokenWithMultipleAudiences_includingCorrect_passes() {
        Jwt jwt = buildJwt(List.of("other-client", EXPECTED_AUDIENCE, "another-service"));
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    @DisplayName("Token with wrong audience fails validation")
    void tokenWithWrongAudience_fails() {
        Jwt jwt = buildJwt(List.of("wrong-service"));
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors()).isNotEmpty();
        // Error description should mention the expected audience
        assertThat(result.getErrors().iterator().next().getDescription())
                .contains(EXPECTED_AUDIENCE);
    }

    @Test
    @DisplayName("Token with empty audience list fails validation")
    void tokenWithEmptyAudience_fails() {
        Jwt jwt = buildJwt(List.of());
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        assertThat(result.hasErrors()).isTrue();
    }

    @Test
    @DisplayName("Token with null audience fails validation")
    void tokenWithNullAudience_fails() {
        // Build JWT without "aud" claim
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .claim("sub", "user-123")
                .claim("iss", "http://keycloak/realms/test")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        OAuth2TokenValidatorResult result = validator.validate(jwt);
        assertThat(result.hasErrors()).isTrue();
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Jwt buildJwt(List<String> audiences) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .claim("sub", "user-123")
                .claim("iss", "http://keycloak/realms/test")
                .claim("aud", audiences)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }
}
