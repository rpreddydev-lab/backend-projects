package com.security.keycloak;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * ManagerControllerTest — Tests for /api/manager/** endpoints.
 *
 * Verifies:
 *  - Manager AND admin can access /api/manager/dashboard (role hierarchy in action)
 *  - User cannot access /api/manager/** (403)
 *  - /api/manager/reports is admin-only (method-level override)
 */
@DisplayName("Manager Controller RBAC Integration Tests")
class ManagerControllerTest extends BaseIntegrationTest {

    @Test
    @DisplayName("GET /api/manager/dashboard — user role is FORBIDDEN")
    void dashboard_userRole_returns403() {
        given()
            .auth().oauth2(aliceToken())
            .when()
                .get("/api/manager/dashboard")
            .then()
                .statusCode(403);
    }

    @Test
    @DisplayName("GET /api/manager/dashboard — manager role returns 200")
    void dashboard_managerRole_returns200() {
        given()
            .auth().oauth2(bobToken())
            .when()
                .get("/api/manager/dashboard")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON);
    }

    @Test
    @DisplayName("GET /api/manager/dashboard — admin role returns 200 (role hierarchy)")
    void dashboard_adminRole_returns200ViaHierarchy() {
        given()
            .auth().oauth2(carolToken())
            .when()
                .get("/api/manager/dashboard")
            .then()
                .statusCode(200);
    }

    @Test
    @DisplayName("GET /api/manager/reports — manager role is FORBIDDEN (admin-only override)")
    void reports_managerRole_returns403() {
        given()
            .auth().oauth2(bobToken())
            .when()
                .get("/api/manager/reports")
            .then()
                .statusCode(403);
    }

    @Test
    @DisplayName("GET /api/manager/reports — admin role returns 200")
    void reports_adminRole_returns200() {
        given()
            .auth().oauth2(carolToken())
            .when()
                .get("/api/manager/reports")
            .then()
                .statusCode(200);
    }
}
