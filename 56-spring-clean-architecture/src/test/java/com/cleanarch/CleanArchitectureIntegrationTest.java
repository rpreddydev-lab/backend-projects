package com.cleanarch;

import com.cleanarch.web.ProductRequest;
import com.cleanarch.web.ProductResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for Clean Architecture — Product use cases.
 *
 * <p>Demonstrates the clean architecture layers in action:</p>
 * <ul>
 *   <li>Web layer (ProductController) calls use cases, not services</li>
 *   <li>Use cases (CreateProductUseCase, etc.) contain business logic</li>
 *   <li>Domain entity (Product) enforces invariants</li>
 *   <li>Infrastructure adapter (ProductRepositoryAdapter) implements the domain port</li>
 *   <li>No Spring annotations in domain or application layers</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CleanArchitectureIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private static Long productId;

    @Test
    @Order(1)
    @DisplayName("Context loads — all layers wired correctly")
    void contextLoads() {
        assertThat(mockMvc).isNotNull();
    }

    // ──────────────────────────────────────────────────────────────
    // Domain invariants — enforced by the domain entity
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(2)
    @DisplayName("Domain: Product rejects blank name — IllegalArgumentException")
    void domain_blankName_throwsIllegalArgument() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new com.cleanarch.domain.Product("", BigDecimal.TEN, "Test"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name must not be blank");
    }

    @Test
    @Order(3)
    @DisplayName("Domain: Product rejects negative price — IllegalArgumentException")
    void domain_negativePrice_throwsIllegalArgument() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new com.cleanarch.domain.Product("Laptop", new BigDecimal("-1"), "Test"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price must be positive");
    }

    // ──────────────────────────────────────────────────────────────
    // Create — POST /api/products
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(4)
    @DisplayName("POST /api/products — creates product via CreateProductUseCase, returns 201")
    void createProduct_validRequest_returns201() throws Exception {
        ProductRequest req = new ProductRequest("Laptop Pro", new BigDecimal("1299.99"), "Electronics");

        MvcResult result = mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Laptop Pro"))
                .andExpect(jsonPath("$.price").value(1299.99))
                .andExpect(jsonPath("$.category").value("Electronics"))
                .andReturn();

        ProductResponse resp = objectMapper.readValue(
                result.getResponse().getContentAsString(), ProductResponse.class);
        productId = resp.getId();
    }

    @Test
    @Order(5)
    @DisplayName("POST /api/products — missing name returns 400 (web layer validation)")
    void createProduct_missingName_returns400() throws Exception {
        ProductRequest req = new ProductRequest("", new BigDecimal("99.99"), "Test");
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(6)
    @DisplayName("POST /api/products — duplicate name returns 409 (use case business rule)")
    void createProduct_duplicateName_returns409() throws Exception {
        ProductRequest req = new ProductRequest("Laptop Pro", new BigDecimal("999.00"), "Tech");
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    // ──────────────────────────────────────────────────────────────
    // Read — GET /api/products
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(7)
    @DisplayName("GET /api/products — returns list of all products")
    void getAllProducts_returnsNonEmptyList() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(
                        org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
    }

    @Test
    @Order(8)
    @DisplayName("GET /api/products/{id} — returns product from GetProductUseCase")
    void getProduct_existingId_returnsProduct() throws Exception {
        mockMvc.perform(get("/api/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(productId))
                .andExpect(jsonPath("$.name").value("Laptop Pro"));
    }

    @Test
    @Order(9)
    @DisplayName("GET /api/products/{id} — non-existent id returns 404")
    void getProduct_nonExistentId_returns404() throws Exception {
        mockMvc.perform(get("/api/products/99999"))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────
    // Update — PUT /api/products/{id}
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(10)
    @DisplayName("PUT /api/products/{id} — updates product via UpdateProductUseCase")
    void updateProduct_validRequest_returns200() throws Exception {
        ProductRequest req = new ProductRequest("Laptop Pro v2", new BigDecimal("1399.99"), "Electronics");

        mockMvc.perform(put("/api/products/" + productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Laptop Pro v2"))
                .andExpect(jsonPath("$.price").value(1399.99));
    }

    @Test
    @Order(10)
    @DisplayName("PUT /api/products/{id} — persisted mutations survive a re-fetch")
    void updateProduct_mutationsPersisted() throws Exception {
        ProductRequest req = new ProductRequest("Laptop Pro v2", new BigDecimal("1399.99"), "Electronics");

        mockMvc.perform(put("/api/products/" + productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());

        // Re-fetch and verify the updated values are actually in the DB
        mockMvc.perform(get("/api/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Laptop Pro v2"))
                .andExpect(jsonPath("$.price").value(1399.99))
                .andExpect(jsonPath("$.category").value("Electronics"));
    }

    @Test
    @Order(11)
    @DisplayName("PUT /api/products/{id} — non-existent returns 404")
    void updateProduct_nonExistent_returns404() throws Exception {
        ProductRequest req = new ProductRequest("Ghost", new BigDecimal("1.00"), null);
        mockMvc.perform(put("/api/products/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────
    // Create a second product for further tests
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(12)
    @DisplayName("POST /api/products — create second product")
    void createSecondProduct_succeeds() throws Exception {
        ProductRequest req = new ProductRequest("Wireless Mouse", new BigDecimal("29.99"), "Accessories");
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Wireless Mouse"));
    }

    @Test
    @Order(13)
    @DisplayName("GET /api/products — list now contains 2 products")
    void getAllProducts_afterTwoCreates_returnsTwoProducts() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    // ──────────────────────────────────────────────────────────────
    // Delete — DELETE /api/products/{id}
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(14)
    @DisplayName("DELETE /api/products/{id} — deletes product via DeleteProductUseCase")
    void deleteProduct_existingId_returns204() throws Exception {
        mockMvc.perform(delete("/api/products/" + productId))
                .andExpect(status().isNoContent());
    }

    @Test
    @Order(15)
    @DisplayName("GET /api/products/{id} — after deletion returns 404")
    void getProduct_afterDeletion_returns404() throws Exception {
        mockMvc.perform(get("/api/products/" + productId))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(16)
    @DisplayName("DELETE /api/products/{id} — non-existent returns 404")
    void deleteProduct_nonExistent_returns404() throws Exception {
        mockMvc.perform(delete("/api/products/99999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(17)
    @DisplayName("GET /api/products — after deletion, list has 1 product")
    void getAllProducts_afterDeletion_returnsOneProduct() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Wireless Mouse"));
    }
}
