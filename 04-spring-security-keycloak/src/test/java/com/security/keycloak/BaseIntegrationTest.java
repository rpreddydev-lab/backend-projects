package com.security.keycloak;

import dasniko.testcontainers.keycloak.KeycloakContainer;
import io.restassured.RestAssured;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * BaseIntegrationTest — Concept: Singleton Testcontainers Pattern
 *
 * Testcontainers best practice: use a SINGLE container instance shared across
 * ALL test classes. Starting Keycloak takes ~20-30 seconds. Without this pattern,
 * each test class would start a fresh container → test suite takes 5-10 minutes.
 *
 * How singleton pattern works:
 *  1. Container declared as `static final` — JVM class-level (not instance-level)
 *  2. `@Container` with `@Testcontainers` on the base class
 *  3. Testcontainers manages lifecycle: starts before first test, stops after JVM shutdown
 *  4. All subclasses inherit the same static container instance
 *
 * The KeycloakContainer (dasniko/testcontainers-keycloak) starts Keycloak with:
 *  - The realm imported from test-realm.json (users, roles, client, mappers)
 *  - An admin console accessible via getAuthServerUrl()
 *
 * @DynamicPropertySource injects the container's URL into Spring's property
 * sources BEFORE the ApplicationContext is created. This is the hook that
 * overrides `spring.security.oauth2.resourceserver.jwt.issuer-uri` with the
 * real Testcontainer URL instead of the placeholder in application-test.properties.
 *
 * Audience validation: since our AudienceValidator checks for "masterclass-client"
 * in the "aud" claim, the realm import includes an audience mapper that adds
 * "masterclass-client" to every token.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    /**
     * TRUE singleton container — started once for the entire test suite JVM.
     * Using a static initializer block instead of @Testcontainers/@Container
     * ensures exactly ONE container is started regardless of how many test
     * classes extend this base. Spring context caching then works correctly
     * because the issuer URI (including port) never changes between test classes.
     */
    static final KeycloakContainer KEYCLOAK;

    static {
        KEYCLOAK = new KeycloakContainer("quay.io/keycloak/keycloak:24.0.1")
                .withRealmImportFile("keycloak/test-realm.json");
        KEYCLOAK.start();
    }

    @LocalServerPort
    int port;

    @BeforeEach
    void configureRestAssured() {
        RestAssured.port = port;
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    /**
     * Injects Keycloak issuer URI into Spring Boot's property sources.
     *
     * Called BEFORE ApplicationContext initialization — critical so that
     * NimbusJwtDecoder can discover the JWK Set URI from the correct Keycloak instance.
     *
     * The issuer URI format: http://<host>:<port>/realms/<realmName>
     * Must match EXACTLY the "iss" claim in tokens issued by Keycloak.
     */
    @DynamicPropertySource
    static void keycloakProperties(DynamicPropertyRegistry registry) {
        String base = KEYCLOAK.getAuthServerUrl();
        if (!base.endsWith("/")) base = base + "/";
        final String authServerUrl = base;

        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> authServerUrl + "realms/masterclass");

        registry.add("app.security.keycloak.client-id", () -> "masterclass-client");

        // Multi-tenancy property — update to use the actual container URL
        registry.add("app.multitenancy.tenants.masterclass",
                () -> authServerUrl + "realms/masterclass");

        // Service-to-service token URI
        registry.add("spring.security.oauth2.client.provider.keycloak-service.token-uri",
                () -> authServerUrl + "realms/masterclass/protocol/openid-connect/token");
    }

    // -----------------------------------------------------------------------
    // Shared helper: obtain a real access token from Keycloak via password grant
    // -----------------------------------------------------------------------

    /**
     * Get an access token for a user in the test realm.
     *
     * Uses the Resource Owner Password Credentials (ROPC) grant, which is
     * enabled in the test realm client for testing convenience.
     * NOTE: ROPC should NOT be used in production — use authorization code flow.
     *
     * @param username e.g. "alice", "bob", "carol"
     * @param password e.g. "alice123", "bob123", "carol123"
     * @return raw JWT access token string
     */
    protected String getToken(String username, String password) {
        String baseUri = KEYCLOAK.getAuthServerUrl();
        if (baseUri.endsWith("/")) baseUri = baseUri.substring(0, baseUri.length() - 1);
        var response = io.restassured.RestAssured.given()
                .baseUri(baseUri)
                .basePath("realms/masterclass/protocol/openid-connect/token")
                .formParam("grant_type", "password")
                .formParam("client_id", "masterclass-client")
                .formParam("client_secret", "masterclass-secret")
                .formParam("username", username)
                .formParam("password", password)
                .post();

        if (response.statusCode() != 200) {
            throw new IllegalStateException(
                    "Failed to get token for " + username + ": " + response.body().asString());
        }
        return response.jsonPath().getString("access_token");
    }

    /** Convenience: get Alice's token (ROLE_user). */
    protected String aliceToken() { return getToken("alice", "alice123"); }

    /** Convenience: get Bob's token (ROLE_manager). */
    protected String bobToken() { return getToken("bob", "bob123"); }

    /** Convenience: get Carol's token (ROLE_admin). */
    protected String carolToken() { return getToken("carol", "carol123"); }
}
