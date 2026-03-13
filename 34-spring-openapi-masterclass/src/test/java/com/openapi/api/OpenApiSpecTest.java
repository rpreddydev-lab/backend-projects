package com.openapi.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Verifies that the OpenAPI / Swagger UI endpoints are served correctly.
 *
 * Tests:
 *  - /api-docs       : JSON spec is accessible and valid
 *  - /swagger-ui.html: redirects to Swagger UI
 *  - Spec contains expected tags (Products, Orders, Admin)
 *  - Spec contains security scheme definitions
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiSpecTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /api-docs returns 200 with JSON spec")
    void apiDocsIsAccessible() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"));
    }

    @Test
    @DisplayName("OpenAPI spec contains Products tag")
    void specContainsProductsTag() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[?(@.name == 'Products')]").exists());
    }

    @Test
    @DisplayName("OpenAPI spec contains Orders tag")
    void specContainsOrdersTag() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[?(@.name == 'Orders')]").exists());
    }

    @Test
    @DisplayName("OpenAPI spec contains Admin tag")
    void specContainsAdminTag() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[?(@.name == 'Admin')]").exists());
    }

    @Test
    @DisplayName("OpenAPI spec declares bearerAuth security scheme")
    void specHasBearerAuthScheme() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists());
    }

    @Test
    @DisplayName("OpenAPI spec declares apiKeyAuth security scheme")
    void specHasApiKeyScheme() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.apiKeyAuth").exists());
    }

    @Test
    @DisplayName("OpenAPI spec contains /api/v1/products path")
    void specContainsProductsPath() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/products']").exists());
    }

    @Test
    @DisplayName("OpenAPI spec contains /api/v1/orders path")
    void specContainsOrdersPath() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/orders']").exists());
    }

    @Test
    @DisplayName("GET /swagger-ui/index.html returns 200")
    void swaggerUiIsAccessible() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }
}
