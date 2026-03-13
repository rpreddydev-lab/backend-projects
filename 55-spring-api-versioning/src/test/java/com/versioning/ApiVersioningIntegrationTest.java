package com.versioning;

import com.versioning.domain.Product;
import com.versioning.domain.ProductRepository;
import com.versioning.dto.ProductRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for the three API versioning strategies:
 * <ol>
 *   <li>URL path versioning (/api/v1, /api/v2, /api/v3)</li>
 *   <li>Request header versioning (API-Version: 1|2|3)</li>
 *   <li>Content-negotiation / Accept header versioning</li>
 * </ol>
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class ApiVersioningIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired ProductRepository productRepository;

    private static Long productId;

    @BeforeEach
    void seed() {
        if (productRepository.count() == 0) {
            Product p = Product.builder()
                    .name("Laptop")
                    .price(999.99)
                    .category("Electronics")
                    .description("High-performance laptop")
                    .tags("electronics,laptop,sale")
                    .build();
            productId = productRepository.save(p).getId();
        } else if (productId == null) {
            productId = productRepository.findAll().get(0).getId();
        }
    }

    @Test
    @Order(1)
    @DisplayName("Context loads successfully")
    void contextLoads() {
        org.assertj.core.api.Assertions.assertThat(mockMvc).isNotNull();
    }

    // ──────────────────────────────────────────────────────────────
    // Strategy 1: URL Path Versioning
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(2)
    @DisplayName("URL v1: GET /api/v1/products — returns id, name, price only (no category)")
    void urlV1_getAllProducts_returnsV1Fields() throws Exception {
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(header().string("Deprecation", "true"))
                .andExpect(jsonPath("$[0].id").exists())
                .andExpect(jsonPath("$[0].name").value("Laptop"))
                .andExpect(jsonPath("$[0].price").value(999.99))
                .andExpect(jsonPath("$[0].category").doesNotExist())
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    @Order(3)
    @DisplayName("URL v2: GET /api/v2/products — returns id, name, price, category (no description)")
    void urlV2_getAllProducts_returnsV2Fields() throws Exception {
        mockMvc.perform(get("/api/v2/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Laptop"))
                .andExpect(jsonPath("$[0].category").value("Electronics"))
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    @Order(4)
    @DisplayName("URL v3: GET /api/v3/products — returns all fields including description and tags")
    void urlV3_getAllProducts_returnsV3Fields() throws Exception {
        mockMvc.perform(get("/api/v3/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Laptop"))
                .andExpect(jsonPath("$[0].category").value("Electronics"))
                .andExpect(jsonPath("$[0].description").value("High-performance laptop"))
                .andExpect(jsonPath("$[0].tags").isArray());
    }

    @Test
    @Order(5)
    @DisplayName("URL v1: GET /api/v1/products/{id} — returns V1 shape with Deprecation header")
    void urlV1_getById_returnsV1WithDeprecationHeader() throws Exception {
        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(header().string("Deprecation", "true"))
                .andExpect(jsonPath("$.name").value("Laptop"))
                .andExpect(jsonPath("$.category").doesNotExist());
    }

    @Test
    @Order(6)
    @DisplayName("URL v3: POST /api/v3/products — creates product, returns 201")
    void urlV3_createProduct_returns201() throws Exception {
        ProductRequest req = new ProductRequest("Phone", 499.0, "Mobile", "Smartphone", "mobile,android");
        mockMvc.perform(post("/api/v3/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Phone"))
                .andExpect(jsonPath("$.tags").isArray());
    }

    @Test
    @Order(7)
    @DisplayName("URL v3: GET /api/v3/products/{id} — non-existent returns 404")
    void urlV3_getById_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v3/products/99999"))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────
    // Strategy 2: Header Versioning
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(8)
    @DisplayName("Header v1: GET /api/products/header with API-Version: 1 — returns V1 shape")
    void headerV1_getAllProducts_returnsV1Shape() throws Exception {
        mockMvc.perform(get("/api/products/header")
                        .header("API-Version", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Laptop"))
                .andExpect(jsonPath("$[0].category").doesNotExist());
    }

    @Test
    @Order(9)
    @DisplayName("Header v2: GET /api/products/header with API-Version: 2 — returns V2 shape")
    void headerV2_getAllProducts_returnsV2Shape() throws Exception {
        mockMvc.perform(get("/api/products/header")
                        .header("API-Version", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("Electronics"))
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    @Order(10)
    @DisplayName("Header default: GET /api/products/header without API-Version — returns V3 (latest)")
    void headerDefault_getAllProducts_returnsV3Shape() throws Exception {
        mockMvc.perform(get("/api/products/header"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("High-performance laptop"))
                .andExpect(jsonPath("$[0].tags").isArray());
    }

    @Test
    @Order(11)
    @DisplayName("Header v1: GET /api/products/header/{id} with API-Version: 1 — returns V1")
    void headerV1_getById_returnsV1Shape() throws Exception {
        mockMvc.perform(get("/api/products/header/" + productId)
                        .header("API-Version", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(999.99))
                .andExpect(jsonPath("$.category").doesNotExist());
    }

    // ──────────────────────────────────────────────────────────────
    // Strategy 3: Content Negotiation Versioning
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(12)
    @DisplayName("Media v1: Accept: application/vnd.company.product-v1+json — returns V1 shape")
    void mediaV1_getAllProducts_returnsV1Shape() throws Exception {
        mockMvc.perform(get("/api/products/media")
                        .accept("application/vnd.company.product-v1+json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Laptop"))
                .andExpect(jsonPath("$[0].category").doesNotExist());
    }

    @Test
    @Order(13)
    @DisplayName("Media v2: Accept: application/vnd.company.product-v2+json — returns V2 shape")
    void mediaV2_getAllProducts_returnsV2Shape() throws Exception {
        mockMvc.perform(get("/api/products/media")
                        .accept("application/vnd.company.product-v2+json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("Electronics"))
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    @Order(14)
    @DisplayName("Media v3: Accept: application/vnd.company.product-v3+json — returns V3 shape")
    void mediaV3_getAllProducts_returnsV3Shape() throws Exception {
        mockMvc.perform(get("/api/products/media")
                        .accept("application/vnd.company.product-v3+json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("High-performance laptop"))
                .andExpect(jsonPath("$[0].tags").isArray());
    }

    @Test
    @Order(15)
    @DisplayName("Media default: Accept: application/json — returns V3 (latest)")
    void mediaDefault_getAllProducts_returnsV3Shape() throws Exception {
        mockMvc.perform(get("/api/products/media")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tags").isArray());
    }

    @Test
    @Order(16)
    @DisplayName("Media v1: GET /api/products/media/{id} — returns V1 shape")
    void mediaV1_getById_returnsV1Shape() throws Exception {
        mockMvc.perform(get("/api/products/media/" + productId)
                        .accept("application/vnd.company.product-v1+json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Laptop"))
                .andExpect(jsonPath("$.category").doesNotExist());
    }
}
