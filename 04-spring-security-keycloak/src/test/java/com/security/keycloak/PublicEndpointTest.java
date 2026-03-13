package com.security.keycloak;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * PublicEndpointTest — Tests for unauthenticated public endpoints.
 *
 * These endpoints must be accessible WITHOUT any Bearer token.
 * Verifies that SecurityConfig correctly permits /api/public/** without authentication.
 */
@DisplayName("Public Endpoint Tests")
class PublicEndpointTest extends BaseIntegrationTest {

    @Test
    @DisplayName("GET /api/public/health returns 200 without authentication")
    void healthEndpoint_noAuth_returns200() {
        given()
            .when()
                .get("/api/public/health")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("status", equalTo("UP"))
                .body("timestamp", notNullValue())
                .body("service", equalTo("spring-security-keycloak-masterclass"));
    }

    @Test
    @DisplayName("GET /api/public/info returns service info without authentication")
    void infoEndpoint_noAuth_returns200() {
        given()
            .when()
                .get("/api/public/info")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("name", notNullValue())
                .body("auth", notNullValue());
    }

    @Test
    @DisplayName("GET /api/user/me returns 401 without token")
    void userEndpoint_noAuth_returns401() {
        given()
            .when()
                .get("/api/user/me")
            .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("GET /api/admin/info returns 401 without token")
    void adminEndpoint_noAuth_returns401() {
        given()
            .when()
                .get("/api/admin/info")
            .then()
                .statusCode(401);
    }
}
