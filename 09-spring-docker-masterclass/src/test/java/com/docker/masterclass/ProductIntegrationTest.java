package com.docker.masterclass;

import com.docker.masterclass.dto.ProductDto;
import com.docker.masterclass.repository.ProductRepository;
import com.docker.masterclass.service.ProductService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full integration test using Testcontainers.
 *
 * <p>Docker concept: These tests spin up real PostgreSQL and Redis
 * containers via Testcontainers. Every test runs against the same
 * DB engine and cache used in production, catching issues that
 * H2 in-memory mocks would miss (e.g., SQL dialect differences).
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ProductIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductService productService;

    private static Long createdProductId;

    // ── CREATE ───────────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("POST /api/products → 201 Created")
    void shouldCreateProduct() {
        ProductDto.Request request = new ProductDto.Request();
        request.setName("Testcontainers in Action");
        request.setDescription("Docker-powered integration testing");
        request.setPrice(new BigDecimal("39.99"));
        request.setStock(50);

        ResponseEntity<ProductDto.Response> response =
                restTemplate.postForEntity("/api/products", request, ProductDto.Response.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getName()).isEqualTo("Testcontainers in Action");
        assertThat(response.getBody().getId()).isPositive();

        createdProductId = response.getBody().getId();
    }

    // ── READ (with cache) ────────────────────────────────────

    @Test
    @Order(2)
    @DisplayName("GET /api/products/{id} → 200 OK (first call populates Redis cache)")
    void shouldGetProductById() {
        assertThat(createdProductId).isNotNull();

        ResponseEntity<ProductDto.Response> response =
                restTemplate.getForEntity("/api/products/" + createdProductId, ProductDto.Response.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getName()).isEqualTo("Testcontainers in Action");
    }

    @Test
    @Order(3)
    @DisplayName("GET /api/products/{id} → 200 OK (second call served from Redis cache)")
    void shouldGetProductByIdFromCache() {
        // Second call – should be served from Redis cache (Testcontainers Redis)
        ResponseEntity<ProductDto.Response> response =
                restTemplate.getForEntity("/api/products/" + createdProductId, ProductDto.Response.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getId()).isEqualTo(createdProductId);
    }

    // ── UPDATE ───────────────────────────────────────────────

    @Test
    @Order(4)
    @DisplayName("PUT /api/products/{id} → 200 OK with updated data")
    void shouldUpdateProduct() {
        ProductDto.Request updateRequest = new ProductDto.Request();
        updateRequest.setName("Testcontainers in Action \u2013 Updated");
        updateRequest.setDescription("Updated description");
        updateRequest.setPrice(new BigDecimal("44.99"));
        updateRequest.setStock(75);

        HttpEntity<ProductDto.Request> entity = new HttpEntity<>(updateRequest);
        ResponseEntity<ProductDto.Response> response =
                restTemplate.exchange("/api/products/" + createdProductId,
                        HttpMethod.PUT, entity, ProductDto.Response.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getName()).isEqualTo("Testcontainers in Action – Updated");
        assertThat(response.getBody().getPrice()).isEqualByComparingTo("44.99");
    }

    // ── DELETE (soft) ────────────────────────────────────────

    @Test
    @Order(5)
    @DisplayName("DELETE /api/products/{id} → 204 No Content (soft delete)")
    void shouldSoftDeleteProduct() {
        restTemplate.delete("/api/products/" + createdProductId);

        // Verify it's soft-deleted (active=false) in the real PostgreSQL container
        boolean exists = productRepository.findById(createdProductId)
                .map(p -> !p.getActive())
                .orElse(false);
        assertThat(exists).isTrue();
    }

    // ── NOT FOUND ────────────────────────────────────────────

    @Test
    @Order(6)
    @DisplayName("GET /api/products/9999 → 404 Not Found")
    void shouldReturn404ForMissingProduct() {
        ResponseEntity<String> response =
                restTemplate.getForEntity("/api/products/9999", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── DOCKER INFO ──────────────────────────────────────────

    @Test
    @Order(7)
    @DisplayName("GET /api/docker-info → 200 OK with container info")
    void shouldReturnDockerInfo() {
        ResponseEntity<String> response =
                restTemplate.getForEntity("/api/docker-info", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("activeProfile");
    }

    // ── ACTUATOR HEALTH ──────────────────────────────────────

    @Test
    @Order(8)
    @DisplayName("GET /actuator/health → 200 OK")
    void shouldReturnHealthUp() {
        ResponseEntity<String> response =
                restTemplate.getForEntity("/actuator/health", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("UP");
    }
}
