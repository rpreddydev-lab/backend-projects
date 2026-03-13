package com.multitenancy.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.multitenancy.context.TenantContext;
import com.multitenancy.controller.ProductController.CreateProductRequest;
import com.multitenancy.controller.ProductController.UpdateProductRequest;
import com.multitenancy.entity.Product;
import com.multitenancy.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration test demonstrating row-level tenant isolation:
 * - Tenant "acme" cannot see "globex" data and vice versa.
 * - All requests carry X-Tenant-ID header to set TenantContext via TenantInterceptor.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MultitenancyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void clearDb() {
        productRepository.deleteAll();
        TenantContext.clear();
    }

    // ── CREATE ────────────────────────────────────────────────────────────────

    @Test
    void createProduct_setsCorrectTenant() throws Exception {
        var req = new CreateProductRequest("Widget", "A widget", 9.99, 10);

        mockMvc.perform(post("/api/products")
                        .header("X-Tenant-ID", "acme")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Widget"))
                .andExpect(jsonPath("$.tenantId").value("acme"));
    }

    // ── TENANT ISOLATION ─────────────────────────────────────────────────────

    @Test
    void tenantIsolation_acmeCannotSeeGlobexProducts() throws Exception {
        // Create product for "acme"
        createProduct("acme", "Acme Widget", 10.0);
        // Create product for "globex"
        createProduct("globex", "Globex Gadget", 20.0);

        // Acme sees only its own product
        mockMvc.perform(get("/api/products").header("X-Tenant-ID", "acme"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Acme Widget"));

        // Globex sees only its own product
        mockMvc.perform(get("/api/products").header("X-Tenant-ID", "globex"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Globex Gadget"));
    }

    @Test
    void tenantIsolation_cannotAccessOtherTenantProduct() throws Exception {
        // Create product for "acme"
        Long acmeId = createProduct("acme", "Acme Only", 15.0);

        // "globex" cannot access acme's product
        mockMvc.perform(get("/api/products/{id}", acmeId)
                        .header("X-Tenant-ID", "globex"))
                .andExpect(status().isNotFound());
    }

    @Test
    void tenantIsolation_cannotDeleteOtherTenantProduct() throws Exception {
        Long acmeId = createProduct("acme", "Acme Product", 5.0);

        mockMvc.perform(delete("/api/products/{id}", acmeId)
                        .header("X-Tenant-ID", "globex"))
                .andExpect(status().isNotFound());

        // Product still exists for acme
        mockMvc.perform(get("/api/products/{id}", acmeId)
                        .header("X-Tenant-ID", "acme"))
                .andExpect(status().isOk());
    }

    // ── DEFAULT TENANT ────────────────────────────────────────────────────────

    @Test
    void noHeaderUsesDefaultTenant() throws Exception {
        // Without header, TenantInterceptor falls back to "default"
        var req = new CreateProductRequest("DefaultItem", null, 1.0, 0);
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tenantId").value("default"));
    }

    // ── CRUD ──────────────────────────────────────────────────────────────────

    @Test
    void updateProduct_updatesCorrectly() throws Exception {
        Long id = createProduct("acme", "Old Name", 10.0);

        var update = new UpdateProductRequest("New Name", null, 19.99, null);
        mockMvc.perform(put("/api/products/{id}", id)
                        .header("X-Tenant-ID", "acme")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.price").value(19.99));
    }

    @Test
    void deleteProduct_removesFromDb() throws Exception {
        Long id = createProduct("acme", "ToDelete", 5.0);

        mockMvc.perform(delete("/api/products/{id}", id)
                        .header("X-Tenant-ID", "acme"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products/{id}", id)
                        .header("X-Tenant-ID", "acme"))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchProducts_filtersByName() throws Exception {
        createProduct("acme", "Blue Widget", 10.0);
        createProduct("acme", "Red Gadget", 20.0);

        mockMvc.perform(get("/api/products?search=widget")
                        .header("X-Tenant-ID", "acme"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Blue Widget"));
    }

    @Test
    void countEndpoint_countsTenantProducts() throws Exception {
        createProduct("acme", "P1", 10.0);
        createProduct("acme", "P2", 20.0);
        createProduct("globex", "G1", 30.0);

        mockMvc.perform(get("/api/products/count")
                        .header("X-Tenant-ID", "acme"))
                .andExpect(status().isOk())
                .andExpect(content().string("2"));
    }

    // ── HELPER ────────────────────────────────────────────────────────────────

    private Long createProduct(String tenant, String name, double price) throws Exception {
        var req = new CreateProductRequest(name, null, price, 0);
        MvcResult result = mockMvc.perform(post("/api/products")
                        .header("X-Tenant-ID", tenant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), Product.class).getId();
    }
}
