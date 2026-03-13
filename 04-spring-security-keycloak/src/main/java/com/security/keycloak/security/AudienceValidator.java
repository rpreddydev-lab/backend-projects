package com.security.keycloak.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * AudienceValidator — Concept: JWT Audience (aud) Claim Validation
 *
 * The "aud" (audience) claim identifies the intended recipients of the token.
 * A Resource Server MUST validate that it is in the audience list.
 *
 * Without audience validation, a token issued for Service A could be replayed
 * against Service B (confused deputy attack).
 *
 * RFC 7519 §4.1.3:
 *   "If the principal processing the claim does not identify itself with a value
 *    in the "aud" claim when this claim is present, the JWT MUST be rejected."
 *
 * Keycloak audience configuration:
 *   In Keycloak admin UI:
 *     Clients → <your-client> → Client Scopes → Add Mapper → Audience
 *     Set "Included Client Audience" to your client ID.
 *   This adds the client ID to the "aud" claim of issued tokens.
 *
 * Spring Security's default JwtDecoder validates "iss" and "exp" but NOT "aud".
 * This validator is added to the JwtDecoder via JwtDecoderConfig.
 *
 * Example token:
 * {
 *   "iss": "http://localhost:8080/realms/masterclass",
 *   "aud": ["masterclass-client", "account"],
 *   "sub": "user-uuid",
 *   "exp": 1234567890
 * }
 */
@Component
public class AudienceValidator implements OAuth2TokenValidator<Jwt> {

    private static final Logger log = LoggerFactory.getLogger(AudienceValidator.class);

    private final String expectedAudience;

    /** Spring-managed constructor — @Value resolved by Spring. */
    public AudienceValidator(
            @Value("${app.security.keycloak.client-id:masterclass-client}") String expectedAudience) {
        this.expectedAudience = expectedAudience;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        List<String> audience = jwt.getAudience();
        if (audience != null && audience.contains(expectedAudience)) {
            return OAuth2TokenValidatorResult.success();
        }

        log.warn("[AUTH] JWT audience validation failed. Expected '{}', got {}. Subject={}",
                expectedAudience, jwt.getAudience(), jwt.getSubject());

        OAuth2Error error = new OAuth2Error(
                OAuth2ErrorCodes.INVALID_TOKEN,
                "Token audience '" + jwt.getAudience() + "' does not contain '" + expectedAudience + "'",
                "https://tools.ietf.org/html/rfc7519#section-4.1.3");

        return OAuth2TokenValidatorResult.failure(error);
    }
}
