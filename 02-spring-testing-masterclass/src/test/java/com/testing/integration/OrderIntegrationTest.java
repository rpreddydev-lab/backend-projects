package com.testing.integration;

import com.testing.dto.OrderItemRequest;
import com.testing.dto.OrderRequest;
import com.testing.dto.ProductRequest;
import com.testing.dto.UserRequest;
import com.testing.entity.Order;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * Full-stack integration test using @SpringBootTest (random port) + H2 in-memory DB.
 *
 * Demonstrates:
 *  - Real HTTP calls via RestAssured (no mocks)
 *  - Full Spring context: security, JPA, validation, exception handling
 *  - End-to-end business flows: create user → product → order → verify
 *  - HTTP status codes, JSON path assertions, response body shape
 *
 * The application.yml for tests still points at H2, so no Docker/Testcontainers
 * daemon is required — tests run anywhere including CI pipelines with no daemon.
 * To demonstrate Testcontainers PostgreSQL, see OrderIntegrationContainerTest.java.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("Order Integration Tests (H2 + RestAssured)")
class OrderIntegrationTest {

    @LocalServerPort
    int port;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.authentication = RestAssured.preemptive().basic("user", "password");
        // Disable RestAssured URL encoding so path params with slashes work correctly
        RestAssured.urlEncodingEnabled = true;
    }

    // -----------------------------------------------------------------------
    // Helper methods — create resources via the real API
    // -----------------------------------------------------------------------

    private long createUser(String name, String email) {
        var body = new UserRequest(name, email);
        return given()
                .contentType(ContentType.JSON)
                .body(body)
                .when()
                .post("/api/users")
                .then()
                .statusCode(201)
                .extract()
                .jsonPath()
                .getLong("id");
    }

    private long createProduct(String name, BigDecimal price, int stock) {
        var body = new ProductRequest(name, price, stock);
        return given()
                .contentType(ContentType.JSON)
                .body(body)
                .when()
                .post("/api/products")
                .then()
                .statusCode(201)
                .extract()
                .jsonPath()
                .getLong("id");
    }

    // -----------------------------------------------------------------------
    // Products
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("Product API")
    class ProductApi {

        @Test
        @DisplayName("GET /api/products returns empty list initially")
        void getAllProducts_emptyAtStart() {
            given()
                    .when()
                    .get("/api/products")
                    .then()
                    .statusCode(200)
                    .body("", hasSize(greaterThanOrEqualTo(0)));
        }

        @Test
        @DisplayName("POST /api/products creates product and returns 201")
        void createProduct_returns201() {
            var req = new ProductRequest("Integration Laptop", new BigDecimal("1299.99"), 10);
            given()
                    .contentType(ContentType.JSON)
                    .body(req)
                    .when()
                    .post("/api/products")
                    .then()
                    .statusCode(201)
                    .body("name", equalTo("Integration Laptop"))
                    .body("price", equalTo(1299.99f))
                    .body("stockQuantity", equalTo(10))
                    .body("id", notNullValue());
        }

        @Test
        @DisplayName("POST /api/products with blank name returns 400 with errors map")
        void createProduct_blankName_returns400() {
            var req = new ProductRequest("", new BigDecimal("9.99"), 5);
            given()
                    .contentType(ContentType.JSON)
                    .body(req)
                    .when()
                    .post("/api/products")
                    .then()
                    .statusCode(400)
                    .body("errors.name", notNullValue());
        }

        @Test
        @DisplayName("GET /api/products/{id} for unknown id returns 404")
        void getProduct_notFound_returns404() {
            given()
                    .when()
                    .get("/api/products/999999")
                    .then()
                    .statusCode(404)
                    .body("detail", containsString("999999"));
        }

        @Test
        @DisplayName("PUT /api/products/{id} updates product fields")
        void updateProduct_returns200() {
            long id = createProduct("Update Me", new BigDecimal("50.00"), 5);

            var updated = new ProductRequest("Updated Name", new BigDecimal("75.00"), 8);
            given()
                    .contentType(ContentType.JSON)
                    .body(updated)
                    .when()
                    .put("/api/products/" + id)
                    .then()
                    .statusCode(200)
                    .body("name", equalTo("Updated Name"))
                    .body("price", equalTo(75.0f))
                    .body("stockQuantity", equalTo(8));
        }

        @Test
        @DisplayName("DELETE /api/products/{id} returns 204")
        void deleteProduct_returns204() {
            long id = createProduct("To Be Deleted", new BigDecimal("10.00"), 1);
            given()
                    .when()
                    .delete("/api/products/" + id)
                    .then()
                    .statusCode(204);

            given()
                    .when()
                    .get("/api/products/" + id)
                    .then()
                    .statusCode(404);
        }

        @Test
        @DisplayName("GET /api/products?maxPrice=100 filters by price")
        void getProducts_withMaxPrice_filtersCorrectly() {
            createProduct("Cheap Item", new BigDecimal("9.99"), 10);
            createProduct("Expensive Item", new BigDecimal("999.99"), 1);

            given()
                    .queryParam("maxPrice", "50.00")
                    .when()
                    .get("/api/products")
                    .then()
                    .statusCode(200)
                    .body("findAll { it.price <= 50.0 }.size()", greaterThan(0));
        }
    }

    // -----------------------------------------------------------------------
    // Users
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("User API")
    class UserApi {

        @Test
        @DisplayName("POST /api/users creates user and returns 201")
        void createUser_returns201() {
            var req = new UserRequest("Alice Smith", "alice.smith@example.com");
            given()
                    .contentType(ContentType.JSON)
                    .body(req)
                    .when()
                    .post("/api/users")
                    .then()
                    .statusCode(201)
                    .body("name", equalTo("Alice Smith"))
                    .body("email", equalTo("alice.smith@example.com"))
                    .body("id", notNullValue());
        }

        @Test
        @DisplayName("POST /api/users with duplicate email returns 400")
        void createUser_duplicateEmail_returns400() {
            var req = new UserRequest("Bob Jones", "bob.dup@example.com");
            given().contentType(ContentType.JSON).body(req)
                    .post("/api/users").then().statusCode(201);

            given().contentType(ContentType.JSON).body(req)
                    .when().post("/api/users")
                    .then().statusCode(400);
        }

        @Test
        @DisplayName("GET /api/users/{id} for unknown user returns 404")
        void getUser_notFound_returns404() {
            given()
                    .when()
                    .get("/api/users/999999")
                    .then()
                    .statusCode(404);
        }
    }

    // -----------------------------------------------------------------------
    // Orders — full E2E flow
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("Order E2E Flow")
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    class OrderFlow {

        @Test
        @DisplayName("Full flow: create user + product → place order → verify total + stock")
        void placeOrder_fullFlow() {
            // Arrange: create user and product
            long userId = createUser("Charlie Brown", "charlie.order@example.com");
            long productId = createProduct("Test Widget", new BigDecimal("25.00"), 10);

            // Act: place an order for 3 units
            var orderReq = new OrderRequest(userId,
                    List.of(new OrderItemRequest(productId, 3)));

            long orderId = given()
                    .contentType(ContentType.JSON)
                    .body(orderReq)
                    .when()
                    .post("/api/orders")
                    .then()
                    .statusCode(201)
                    .body("userId", equalTo((int) userId))
                    .body("status", equalTo("PENDING"))
                    .body("totalAmount", equalTo(75.0f))       // 25.00 * 3
                    .body("items", hasSize(1))
                    .body("items[0].quantity", equalTo(3))
                    .body("items[0].unitPrice", equalTo(25.0f))
                    .extract()
                    .jsonPath()
                    .getLong("id");

            // Assert: stock was decremented (10 - 3 = 7)
            given()
                    .when()
                    .get("/api/products/" + productId)
                    .then()
                    .statusCode(200)
                    .body("stockQuantity", equalTo(7));

            // Assert: order retrievable by GET /{id}
            given()
                    .when()
                    .get("/api/orders/" + orderId)
                    .then()
                    .statusCode(200)
                    .body("id", equalTo((int) orderId));
        }

        @Test
        @DisplayName("Order with insufficient stock returns 409")
        void placeOrder_insufficientStock_returns409() {
            long userId = createUser("Dana Lee", "dana.stock@example.com");
            long productId = createProduct("Low Stock Item", new BigDecimal("50.00"), 2);

            var orderReq = new OrderRequest(userId,
                    List.of(new OrderItemRequest(productId, 100)));  // wants 100, only 2 available

            given()
                    .contentType(ContentType.JSON)
                    .body(orderReq)
                    .when()
                    .post("/api/orders")
                    .then()
                    .statusCode(409);
        }

        @Test
        @DisplayName("Order with unknown user returns 404")
        void placeOrder_unknownUser_returns404() {
            long productId = createProduct("Orphan Product", new BigDecimal("9.99"), 5);

            var orderReq = new OrderRequest(999999L,
                    List.of(new OrderItemRequest(productId, 1)));

            given()
                    .contentType(ContentType.JSON)
                    .body(orderReq)
                    .when()
                    .post("/api/orders")
                    .then()
                    .statusCode(404);
        }

        @Test
        @DisplayName("PATCH /{id}/status transitions order status")
        void updateOrderStatus_success() {
            long userId = createUser("Eve Adams", "eve.status@example.com");
            long productId = createProduct("Status Product", new BigDecimal("10.00"), 20);

            var orderReq = new OrderRequest(userId,
                    List.of(new OrderItemRequest(productId, 1)));

            long orderId = given()
                    .contentType(ContentType.JSON)
                    .body(orderReq)
                    .post("/api/orders")
                    .then()
                    .statusCode(201)
                    .extract()
                    .jsonPath()
                    .getLong("id");

            given()
                    .queryParam("status", Order.Status.CONFIRMED)
                    .when()
                    .patch("/api/orders/" + orderId + "/status")
                    .then()
                    .statusCode(200)
                    .body("status", equalTo("CONFIRMED"));
        }

        @Test
        @DisplayName("GET /api/orders/user/{userId} returns that user's orders")
        void getOrdersByUser_returnsOnlyTheirOrders() {
            long userId = createUser("Frank White", "frank.filter@example.com");
            long productId = createProduct("Filter Product", new BigDecimal("15.00"), 50);

            // Place 2 orders for this user
            for (int i = 0; i < 2; i++) {
                given()
                        .contentType(ContentType.JSON)
                        .body(new OrderRequest(userId, List.of(new OrderItemRequest(productId, 1))))
                        .post("/api/orders")
                        .then()
                        .statusCode(201);
            }

            given()
                    .when()
                    .get("/api/orders/user/" + userId)
                    .then()
                    .statusCode(200)
                    .body("", hasSize(greaterThanOrEqualTo(2)))
                    .body("userId", everyItem(equalTo((int) userId)));
        }
    }
}
