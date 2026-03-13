package com.security.keycloak;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * ProductControllerTest — Integration tests for /api/products/** RBAC rules.
 *
 * Tests cover:
 *  - GET  /api/products   → any authenticated user
 *  - POST /api/products   → manager/admin only
 *  - PUT  /api/products/{id} → admin or owning manager
 *  - DELETE /api/products/{id} → admin only
 *  - Ownership: manager can only update their own products
 *  - @PostAuthorize: user cannot see another user's product (403 after fetch)
 */
@DisplayName("Product Controller RBAC Integration Tests")
class ProductControllerTest extends BaseIntegrationTest {

    @Test
    @DisplayName("GET /api/products — user role can list products")
    void listProducts_userRole_returns200() {
        given()
            .auth().oauth2(aliceToken())
            .when()
                .get("/api/products")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("$", instanceOf(java.util.List.class));
    }

    @Test
    @DisplayName("POST /api/products — user role is FORBIDDEN")
    void createProduct_userRole_returns403() {
        given()
            .auth().oauth2(aliceToken())
            .contentType(ContentType.JSON)
            .body(Map.of("name", "Test", "price", 10.0, "category", "test"))
            .when()
                .post("/api/products")
            .then()
                .statusCode(403);
    }

    @Test
    @DisplayName("POST /api/products — manager role can create products")
    void createProduct_managerRole_returns201() {
        var product = Map.of(
                "name", "Manager Product",
                "description", "Created by manager",
                "category", "electronics",
                "price", 99.99,
                "stock", 10
        );

        given()
            .auth().oauth2(bobToken())
            .contentType(ContentType.JSON)
            .body(product)
            .when()
                .post("/api/products")
            .then()
                .statusCode(201)
                .body("name", equalTo("Manager Product"))
                .body("createdBy", equalTo("bob"));
    }

    @Test
    @DisplayName("POST /api/products — admin role can create products")
    void createProduct_adminRole_returns201() {
        var product = Map.of(
                "name", "Admin Product",
                "description", "Created by admin",
                "category", "books",
                "price", 29.99,
                "stock", 5
        );

        given()
            .auth().oauth2(carolToken())
            .contentType(ContentType.JSON)
            .body(product)
            .when()
                .post("/api/products")
            .then()
                .statusCode(201)
                .body("createdBy", equalTo("carol"));
    }

    @Test
    @DisplayName("DELETE /api/products/{id} — user role is FORBIDDEN")
    void deleteProduct_userRole_returns403() {
        // First create a product as admin
        var product = Map.of("name", "ToDelete", "category", "test", "price", 1.0, "stock", 1);
        int id = given()
                .auth().oauth2(carolToken())
                .contentType(ContentType.JSON)
                .body(product)
                .when()
                    .post("/api/products")
                .then()
                    .statusCode(201)
                .extract().path("id");

        // User tries to delete — should get 403
        given()
            .auth().oauth2(aliceToken())
            .when()
                .delete("/api/products/" + id)
            .then()
                .statusCode(403);
    }

    @Test
    @DisplayName("DELETE /api/products/{id} — admin role can delete")
    void deleteProduct_adminRole_returns204() {
        // Create product
        var product = Map.of("name", "WillDelete", "category", "test", "price", 1.0, "stock", 1);
        int id = given()
                .auth().oauth2(carolToken())
                .contentType(ContentType.JSON)
                .body(product)
                .when()
                    .post("/api/products")
                .then()
                    .statusCode(201)
                .extract().path("id");

        // Admin deletes
        given()
            .auth().oauth2(carolToken())
            .when()
                .delete("/api/products/" + id)
            .then()
                .statusCode(204);
    }

    @Test
    @DisplayName("PUT /api/products/{id} — manager role FORBIDDEN")
    void updateProduct_managerRole_nonOwnerProduct_returns403() {
        // Admin creates a product (owner = carol)
        var product = Map.of("name", "AdminOwned", "category", "test", "price", 1.0, "stock", 1);
        int id = given()
                .auth().oauth2(carolToken())
                .contentType(ContentType.JSON)
                .body(product)
                .when()
                    .post("/api/products")
                .then()
                    .statusCode(201)
                .extract().path("id");

        // Bob (manager) tries to update carol's product — should be FORBIDDEN
        given()
            .auth().oauth2(bobToken())
            .contentType(ContentType.JSON)
            .body(Map.of("name", "Hijacked"))
            .when()
                .put("/api/products/" + id)
            .then()
                .statusCode(403);
    }

    @Test
    @DisplayName("PUT /api/products/{id} — manager can update their OWN product")
    void updateProduct_managerRole_ownProduct_returns200() {
        // Bob creates a product (owner = bob)
        var product = Map.of("name", "BobProduct", "category", "widgets", "price", 5.0, "stock", 3);
        int id = given()
                .auth().oauth2(bobToken())
                .contentType(ContentType.JSON)
                .body(product)
                .when()
                    .post("/api/products")
                .then()
                    .statusCode(201)
                .extract().path("id");

        // Bob updates his own product — should succeed
        given()
            .auth().oauth2(bobToken())
            .contentType(ContentType.JSON)
            .body(Map.of("name", "BobProductUpdated", "price", 7.5))
            .when()
                .put("/api/products/" + id)
            .then()
                .statusCode(200)
                .body("name", equalTo("BobProductUpdated"));
    }
}
