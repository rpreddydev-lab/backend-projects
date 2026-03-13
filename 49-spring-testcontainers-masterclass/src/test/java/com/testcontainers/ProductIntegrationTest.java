package com.testcontainers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testcontainers.domain.ProductRepository;
import com.testcontainers.dto.ProductRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full integration tests using Testcontainers @ServiceConnection.
 *
 * <p>Key Testcontainers concepts demonstrated:</p>
 * <ul>
 *   <li>{@code @Testcontainers} — JUnit 5 extension that manages container lifecycle</li>
 *   <li>{@code @Container} — marks the PostgreSQL container (singleton via static = shared across tests)</li>
 *   <li>{@code @ServiceConnection} — Spring Boot 3.1+ auto-wires DataSource from the container,
 *       no manual {@code @DynamicPropertySource} needed</li>
 *   <li>Flyway runs real migrations against the container before tests</li>
 *   <li>Each test class gets one container start (fast); data cleanup via {@code @BeforeEach}</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
@DisplayName("Product Integration Tests (Testcontainers + PostgreSQL)")
class ProductIntegrationTest {

    // Static = one container shared across all test methods (much faster)
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("testcontainers_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void clearData() {
        // Remove seed data & any test data to start each test clean
        productRepository.deleteAll();
    }

    // ──────────────────────────────────────────────────────────────────────
    // CREATE
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/products — creates a product and returns 201")
    void createProduct_validRequest_returns201() throws Exception {
        ProductRequest req = ProductRequest.builder()
                .name("MacBook Air M3")
                .description("13-inch, 16GB, 512GB SSD")
                .price(new BigDecimal("1299.99"))
                .stock(20)
                .build();

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name", is("MacBook Air M3")))
                .andExpect(jsonPath("$.price", is(1299.99)))
                .andExpect(jsonPath("$.stock", is(20)))
                .andExpect(jsonPath("$.createdAt", notNullValue()));
    }

    @Test
    @DisplayName("POST /api/products — blank name returns 400 validation error")
    void createProduct_blankName_returns400() throws Exception {
        ProductRequest req = ProductRequest.builder()
                .name("")
                .price(new BigDecimal("100.00"))
                .stock(5)
                .build();

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title", is("Validation Error")));
    }

    @Test
    @DisplayName("POST /api/products — negative price returns 400")
    void createProduct_negativePrice_returns400() throws Exception {
        ProductRequest req = ProductRequest.builder()
                .name("Cheap Item")
                .price(new BigDecimal("-5.00"))
                .stock(1)
                .build();

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/products — duplicate name returns 409 Conflict")
    void createProduct_duplicateName_returns409() throws Exception {
        ProductRequest req = ProductRequest.builder()
                .name("Unique Product")
                .price(new BigDecimal("99.99"))
                .stock(5)
                .build();

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title", is("Duplicate Product Name")));
    }

    // ──────────────────────────────────────────────────────────────────────
    // READ
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/products — returns all products")
    void getAllProducts_returnsAll() throws Exception {
        createProduct("Keyboard", "99.99", 10);
        createProduct("Mouse", "49.99", 20);

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @DisplayName("GET /api/products/{id} — returns product by id")
    void getProductById_existingId_returnsProduct() throws Exception {
        Long id = createProductAndGetId("Monitor", "399.99", 3);

        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Monitor")));
    }

    @Test
    @DisplayName("GET /api/products/{id} — non-existent id returns 404")
    void getProductById_nonExistentId_returns404() throws Exception {
        mockMvc.perform(get("/api/products/{id}", 9999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title", is("Product Not Found")));
    }

    @Test
    @DisplayName("GET /api/products/by-price?maxPrice — filters by max price")
    void getByMaxPrice_returnsFilteredProducts() throws Exception {
        createProduct("Budget Item", "50.00", 5);
        createProduct("Mid Item", "150.00", 5);
        createProduct("Premium Item", "500.00", 5);

        mockMvc.perform(get("/api/products/by-price").param("maxPrice", "150.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @DisplayName("GET /api/products/in-stock — returns only in-stock products")
    void getInStock_returnsOnlyProductsWithStock() throws Exception {
        createProduct("Available", "100.00", 5);
        createProductWithStock("Sold Out", "200.00", 0);

        mockMvc.perform(get("/api/products/in-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Available")));
    }

    @Test
    @DisplayName("GET /api/products/out-of-stock — returns only out-of-stock products")
    void getOutOfStock_returnsOnlyZeroStockProducts() throws Exception {
        createProduct("Available", "100.00", 5);
        createProductWithStock("Sold Out", "200.00", 0);

        mockMvc.perform(get("/api/products/out-of-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Sold Out")));
    }

    // ──────────────────────────────────────────────────────────────────────
    // UPDATE
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PUT /api/products/{id} — updates product successfully")
    void updateProduct_existingId_returnsUpdated() throws Exception {
        Long id = createProductAndGetId("Old Name", "100.00", 5);
        ProductRequest update = ProductRequest.builder()
                .name("New Name")
                .price(new BigDecimal("120.00"))
                .stock(10)
                .build();

        mockMvc.perform(put("/api/products/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("New Name")))
                .andExpect(jsonPath("$.price", is(120.00)))
                .andExpect(jsonPath("$.stock", is(10)));
    }

    @Test
    @DisplayName("PUT /api/products/{id} — non-existent id returns 404")
    void updateProduct_nonExistentId_returns404() throws Exception {
        ProductRequest update = ProductRequest.builder()
                .name("Something")
                .price(new BigDecimal("10.00"))
                .stock(1)
                .build();

        mockMvc.perform(put("/api/products/{id}", 9999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────────────
    // DELETE
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("DELETE /api/products/{id} — deletes product successfully")
    void deleteProduct_existingId_returns204() throws Exception {
        Long id = createProductAndGetId("To Delete", "50.00", 3);

        mockMvc.perform(delete("/api/products/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/products/{id} — non-existent id returns 404")
    void deleteProduct_nonExistentId_returns404() throws Exception {
        mockMvc.perform(delete("/api/products/{id}", 9999L))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────────────
    // Actuator
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /actuator/health — returns UP")
    void actuatorHealth_returnsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")));
    }

    // ──────────────────────────────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────────────────────────────

    private void createProduct(String name, String price, int stock) throws Exception {
        ProductRequest req = ProductRequest.builder()
                .name(name).price(new BigDecimal(price)).stock(stock).build();
        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)));
    }

    private void createProductWithStock(String name, String price, int stock) throws Exception {
        createProduct(name, price, stock);
    }

    private Long createProductAndGetId(String name, String price, int stock) throws Exception {
        ProductRequest req = ProductRequest.builder()
                .name(name).price(new BigDecimal(price)).stock(stock).build();
        String response = mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }
}
