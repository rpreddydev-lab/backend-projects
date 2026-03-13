package com.openapi.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openapi.dto.ProductRequest;
import com.openapi.dto.ProductResponse;
import com.openapi.service.ProductService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @MockBean  ProductService productService;

    private ProductResponse sampleResponse() {
        ProductResponse r = new ProductResponse();
        r.setId(1L);
        r.setName("Wireless Keyboard");
        r.setSku("KB-WL-001");
        r.setPrice(new BigDecimal("49.99"));
        r.setStockQuantity(100);
        r.setCategory("Electronics");
        r.setActive(true);
        return r;
    }

    private ProductRequest sampleRequest() {
        ProductRequest r = new ProductRequest();
        r.setName("Wireless Keyboard");
        r.setSku("KB-WL-001");
        r.setPrice(new BigDecimal("49.99"));
        r.setStockQuantity(100);
        r.setCategory("Electronics");
        return r;
    }

    @Test @DisplayName("GET /api/v1/products returns 200")
    void findAll() throws Exception {
        when(productService.findAll()).thenReturn(List.of(sampleResponse()));
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sku").value("KB-WL-001"));
    }

    @Test @DisplayName("GET /api/v1/products/{id} returns 200")
    void findById() throws Exception {
        when(productService.findById(1L)).thenReturn(sampleResponse());
        mockMvc.perform(get("/api/v1/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Wireless Keyboard"));
    }

    @Test @DisplayName("GET /api/v1/products/{id} returns 404 for unknown")
    void findById_notFound() throws Exception {
        when(productService.findById(anyLong())).thenThrow(new EntityNotFoundException("Product not found: 99"));
        mockMvc.perform(get("/api/v1/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }

    @Test @DisplayName("GET /api/v1/products/sku/{sku} returns 200")
    void findBySku() throws Exception {
        when(productService.findBySku("KB-WL-001")).thenReturn(sampleResponse());
        mockMvc.perform(get("/api/v1/products/sku/KB-WL-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("KB-WL-001"));
    }

    @Test @DisplayName("POST /api/v1/products returns 201")
    void create() throws Exception {
        when(productService.create(any())).thenReturn(sampleResponse());
        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test @DisplayName("POST /api/v1/products returns 400 for invalid body")
    void create_invalid() throws Exception {
        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test @DisplayName("PUT /api/v1/products/{id} returns 200")
    void update() throws Exception {
        ProductResponse updated = sampleResponse();
        updated.setName("Updated");
        when(productService.update(eq(1L), any())).thenReturn(updated);
        mockMvc.perform(put("/api/v1/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated"));
    }

    @Test @DisplayName("DELETE /api/v1/products/{id} returns 204")
    void deleteProduct() throws Exception {
        doNothing().when(productService).delete(1L);
        mockMvc.perform(delete("/api/v1/products/1"))
                .andExpect(status().isNoContent());
    }
}
