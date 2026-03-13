package com.security.keycloak;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * UserControllerTest — Tests for /api/user/** endpoints.
 *
 * Verifies:
 *  - Valid token → 200 with correct user info
 *  - JWT claims are correctly extracted (username, userId, roles)
 *  - Role-based access for user-level endpoints
 *  - Token with only ROLE_user can access /api/user but not /api/admin
 */
@DisplayName("User Controller Integration Tests")
class UserControllerTest extends BaseIntegrationTest {

    @Test
    @DisplayName("GET /api/user/me with valid user token returns user info")
    void getMe_withUserToken_returnsUserInfo() {
        String token = aliceToken();

        given()
            .auth().oauth2(token)
            .when()
                .get("/api/user/me")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("username", equalTo("alice"))
                .body("email", equalTo("alice@example.com"))
                .body("userId", notNullValue())
                .body("authorities", notNullValue());
    }

    @Test
    @DisplayName("GET /api/user/claims returns all JWT claims")
    void getClaims_withValidToken_returnsClaimsMap() {
        String token = aliceToken();

        given()
            .auth().oauth2(token)
            .when()
                .get("/api/user/claims")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("sub", notNullValue())
                .body("preferred_username", equalTo("alice"))
                .body("iss", containsString("realms/masterclass"));
    }

    @Test
    @DisplayName("GET /api/user/roles returns ROLE_ prefixed roles")
    void getRoles_withUserToken_returnsRoles() {
        String token = aliceToken();

        given()
            .auth().oauth2(token)
            .when()
                .get("/api/user/roles")
            .then()
                .statusCode(200)
                .body("$", hasItem(containsString("ROLE_user")));
    }

    @Test
    @DisplayName("Manager token also has access to /api/user endpoint (role hierarchy)")
    void getMe_withManagerToken_returnsManagerInfo() {
        String token = bobToken();

        given()
            .auth().oauth2(token)
            .when()
                .get("/api/user/me")
            .then()
                .statusCode(200)
                .body("username", equalTo("bob"));
    }

    @Test
    @DisplayName("Admin token also has access to /api/user endpoint (role hierarchy)")
    void getMe_withAdminToken_returnsAdminInfo() {
        String token = carolToken();

        given()
            .auth().oauth2(token)
            .when()
                .get("/api/user/me")
            .then()
                .statusCode(200)
                .body("username", equalTo("carol"));
    }
}
