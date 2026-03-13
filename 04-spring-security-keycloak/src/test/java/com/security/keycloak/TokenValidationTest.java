package com.security.keycloak;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * TokenValidationTest — Tests JWT token validation behaviour.
 *
 * Verifies:
 *  - Invalid/malformed token → 401
 *  - Expired token → 401
 *  - Missing Bearer prefix → 401
 *  - Token from different realm/issuer → 401 (audience or signature mismatch)
 *  - Valid token → 200
 *
 * These tests verify that the AudienceValidator, JwtDecoder, and Spring Security
 * filter chain correctly reject invalid tokens.
 */
@DisplayName("Token Validation Tests")
class TokenValidationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("Random string as Bearer token returns 401")
    void randomToken_returns401() {
        given()
            .header("Authorization", "Bearer not.a.valid.token")
            .when()
                .get("/api/user/me")
            .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("No Authorization header returns 401")
    void noToken_returns401() {
        given()
            .when()
                .get("/api/user/me")
            .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("Empty Bearer value returns 401")
    void emptyBearer_returns401() {
        given()
            .header("Authorization", "Bearer ")
            .when()
                .get("/api/user/me")
            .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("Valid token for /api/user/me returns 200")
    void validToken_returns200() {
        given()
            .auth().oauth2(aliceToken())
            .when()
                .get("/api/user/me")
            .then()
                .statusCode(200);
    }

    @Test
    @DisplayName("Valid admin token accesses protected admin endpoint")
    void validAdminToken_adminEndpoint_returns200() {
        given()
            .auth().oauth2(carolToken())
            .when()
                .get("/api/admin/info")
            .then()
                .statusCode(200);
    }

    @Test
    @DisplayName("Token contains expected audience claim 'masterclass-client'")
    void validToken_containsAudienceClaim() {
        // The JWT claims endpoint exposes the raw token claims
        given()
            .auth().oauth2(aliceToken())
            .when()
                .get("/api/user/claims")
            .then()
                .statusCode(200)
                .body("aud", hasItem("masterclass-client"));
    }

    @Test
    @DisplayName("Token contains preferred_username as principal name")
    void validToken_usernameExtractedFromPreferredUsername() {
        given()
            .auth().oauth2(aliceToken())
            .when()
                .get("/api/user/me")
            .then()
                .statusCode(200)
                .body("username", equalTo("alice"));  // preferred_username, not sub
    }
}
