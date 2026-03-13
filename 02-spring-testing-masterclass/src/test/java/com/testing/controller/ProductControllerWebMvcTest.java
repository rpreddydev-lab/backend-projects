package com.testing.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testing.dto.ProductRequest;
import com.testing.dto.ProductResponse;
import com.testing.service.ProductService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * @WebMvcTest slice — loads ONLY the web layer (controllers, filters, exception handlers).
 * No DB, no full context. Service is mocked with @MockBean.
 *
 * Demonstrates:
 * - MockMvc request building and response assertions
 * - @WithMockUser for security
 * - Validation error 400 response
 * - 404 from exception handler
 * - JSON path assertions
 */
@WebMvcTest(ProductController.class)
@DisplayName("ProductController — @WebMvcTest")
class ProductControllerWebMvcTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @MockBean ProductService productService;

    // ─── GET /api/products ────────────────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/products")
    class GetAll {

        @Test
        @WithMockUser
        @DisplayName("returns 200 with list of products")
        void getAll_returns200WithProducts() throws Exception {
            given(productService.findAll()).willReturn(List.of(
                    new ProductResponse(1L, "Laptop", new BigDecimal("999.99"), 10),
                    new ProductResponse(2L, "Mouse",  new BigDecimal("29.99"),  50)
            ));

            mockMvc.perform(get("/api/products"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].name").value("Laptop"))
                    .andExpect(jsonPath("$[0].price").value(999.99))
                    .andExpect(jsonPath("$[1].name").value("Mouse"));
        }

        @Test
        @WithMockUser
        @DisplayName("returns empty list when no products")
        void getAll_whenEmpty_returns200WithEmptyList() throws Exception {
            given(productService.findAll()).willReturn(List.of());

            mockMvc.perform(get("/api/products"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(0));
        }
    }

    // ─── GET /api/products/{id} ───────────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/products/{id}")
    class GetById {

        @Test
        @WithMockUser
        @DisplayName("returns 200 with product when found")
        void getById_whenFound_returns200() throws Exception {
            given(productService.findById(1L))
                    .willReturn(new ProductResponse(1L, "Laptop", new BigDecimal("999.99"), 10));

            mockMvc.perform(get("/api/products/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.name").value("Laptop"))
                    .andExpect(jsonPath("$.stockQuantity").value(10));
        }

        @Test
        @WithMockUser
        @DisplayName("returns 404 when product not found")
        void getById_whenNotFound_returns404() throws Exception {
            given(productService.findById(99L))
                    .willThrow(new NoSuchElementException("Product not found: 99"));

            mockMvc.perform(get("/api/products/99"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value("Product not found: 99"));
        }
    }

    // ─── POST /api/products ───────────────────────────────────────────────────

    @Nested
    @DisplayName("POST /api/products")
    class Create {

        @Test
        @WithMockUser
        @DisplayName("returns 201 with created product")
        void create_withValidRequest_returns201() throws Exception {
            var request = new ProductRequest("Keyboard", new BigDecimal("79.99"), 30);
            var response = new ProductResponse(3L, "Keyboard", new BigDecimal("79.99"), 30);
            given(productService.create(any())).willReturn(response);

            mockMvc.perform(post("/api/products")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(3))
                    .andExpect(jsonPath("$.name").value("Keyboard"));
        }

        @Test
        @WithMockUser
        @DisplayName("returns 400 when name is blank")
        void create_withBlankName_returns400WithValidationErrors() throws Exception {
            var invalidRequest = new ProductRequest("", new BigDecimal("79.99"), 30);

            mockMvc.perform(post("/api/products")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalidRequest)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.name").exists());
        }

        @Test
        @WithMockUser
        @DisplayName("returns 400 when price is negative")
        void create_withNegativePrice_returns400() throws Exception {
            var invalidRequest = new ProductRequest("Valid Name", new BigDecimal("-1.00"), 10);

            mockMvc.perform(post("/api/products")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalidRequest)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.price").exists());
        }
    }
}
