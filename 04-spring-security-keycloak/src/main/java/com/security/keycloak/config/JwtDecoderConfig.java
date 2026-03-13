package com.security.keycloak.config;

import com.security.keycloak.security.AudienceValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;

/**
 * JwtDecoderConfig — Concept: Configuring and Extending JWT Validation
 *
 * Spring Boot auto-configures a JwtDecoder from:
 *   spring.security.oauth2.resourceserver.jwt.issuer-uri
 *
 * The default decoder validates:
 *   ✓ Signature   — verifies against Keycloak's JWKS endpoint
 *   ✓ Expiry (exp) — token must not be expired
 *   ✓ Not-before (nbf) — token must be active
 *   ✓ Issuer (iss) — must match issuer-uri
 *   ✗ Audience (aud) — NOT validated by default → we add it here
 *
 * This class overrides the auto-configured decoder to add AudienceValidator.
 *
 * Validation chain (DelegatingOAuth2TokenValidator):
 *   1. JwtTimestampValidator  (exp, nbf)
 *   2. JwtIssuerValidator     (iss)
 *   3. AudienceValidator      (aud) ← added by us
 *
 * JWKS caching:
 *   NimbusJwtDecoder caches Keycloak's public keys (JWKS). On key rotation,
 *   the cache is invalidated automatically after the first verification failure.
 *   Configure cache TTL with: spring.security.oauth2.resourceserver.jwt.jwk-set-uri
 *   and NimbusJwtDecoder.withJwkSetUri().cache(Duration) if finer control needed.
 */
@Configuration
public class JwtDecoderConfig {

    @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
    private String issuerUri;

    private final AudienceValidator audienceValidator;

    public JwtDecoderConfig(AudienceValidator audienceValidator) {
        this.audienceValidator = audienceValidator;
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = JwtDecoders.fromOidcIssuerLocation(issuerUri);

        // Chain all validators: timestamp + issuer (defaults) + audience (custom)
        OAuth2TokenValidator<Jwt> defaultValidators =
                JwtValidators.createDefaultWithIssuer(issuerUri);

        OAuth2TokenValidator<Jwt> combined = new DelegatingOAuth2TokenValidator<>(
                defaultValidators, audienceValidator);

        decoder.setJwtValidator(combined);
        return decoder;
    }
}
