package com.security.keycloak;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * AdminControllerTest — Integration tests for /api/admin/** endpoints.
 *
 * Verifies:
 *  - Admin role required for all /api/admin/** endpoints
 *  - User token → 403 (not 401, token is valid but insufficient privileges)
 *  - Manager token → 403 for admin-only endpoints
 *  - Admin token → 200
 *  - Audit endpoints return structured data
 */
@DisplayName("Admin Controller RBAC Integration Tests")
class AdminControllerTest extends BaseIntegrationTest {

    @Test
    @DisplayName("GET /api/admin/info — user role is FORBIDDEN (403)")
    void adminInfo_userRole_returns403() {
        given()
            .auth().oauth2(aliceToken())
            .when()
                .get("/api/admin/info")
            .then()
                .statusCode(403);
    }

    @Test
    @DisplayName("GET /api/admin/info — manager role is FORBIDDEN (403)")
    void adminInfo_managerRole_returns403() {
        given()
            .auth().oauth2(bobToken())
            .when()
                .get("/api/admin/info")
            .then()
                .statusCode(403);
    }

    @Test
    @DisplayName("GET /api/admin/info — admin role returns 200")
    void adminInfo_adminRole_returns200() {
        given()
            .auth().oauth2(carolToken())
            .when()
                .get("/api/admin/info")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON);
    }

    @Test
    @DisplayName("GET /api/admin/audit — admin role can view audit events")
    void auditEvents_adminRole_returns200() {
        given()
            .auth().oauth2(carolToken())
            .queryParam("hours", 1)
            .when()
                .get("/api/admin/audit")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("$", instanceOf(java.util.List.class));
    }

    @Test
    @DisplayName("GET /api/admin/audit/{username} — admin can view user-specific audit")
    void auditByUser_adminRole_returns200() {
        given()
            .auth().oauth2(carolToken())
            .when()
                .get("/api/admin/audit/alice")
            .then()
                .statusCode(200)
                .body("$", instanceOf(java.util.List.class));
    }

    @Test
    @DisplayName("GET /api/admin/audit — user role is FORBIDDEN")
    void auditEvents_userRole_returns403() {
        given()
            .auth().oauth2(aliceToken())
            .when()
                .get("/api/admin/audit")
            .then()
                .statusCode(403);
    }
}
