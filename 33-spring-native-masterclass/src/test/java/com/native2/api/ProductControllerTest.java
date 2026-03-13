package com.native2.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.native2.api.dto.ProductRequest;
import com.native2.api.dto.ProductResponse;
import com.native2.service.ProductService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ProductService productService;

    private ProductResponse sampleResponse() {
        ProductResponse r = new ProductResponse();
        r.setId(1L);
        r.setName("Test Laptop");
        r.setDescription("A powerful laptop");
        r.setPrice(new BigDecimal("999.99"));
        r.setStockQuantity(10);
        r.setCategory("Electronics");
        r.setActive(true);
        return r;
    }

    private ProductRequest sampleRequest() {
        ProductRequest req = new ProductRequest();
        req.setName("Test Laptop");
        req.setDescription("A powerful laptop");
        req.setPrice(new BigDecimal("999.99"));
        req.setStockQuantity(10);
        req.setCategory("Electronics");
        return req;
    }

    @Test
    @DisplayName("GET /api/products returns 200 with list")
    void findAll() throws Exception {
        when(productService.findAll()).thenReturn(List.of(sampleResponse()));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Test Laptop"));
    }

    @Test
    @DisplayName("GET /api/products/{id} returns 200 with product")
    void findById() throws Exception {
        when(productService.findById(1L)).thenReturn(sampleResponse());

        mockMvc.perform(get("/api/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.category").value("Electronics"));
    }

    @Test
    @DisplayName("GET /api/products/{id} returns 404 for unknown id")
    void findById_notFound() throws Exception {
        when(productService.findById(anyLong()))
                .thenThrow(new EntityNotFoundException("Product not found: 99"));

        mockMvc.perform(get("/api/products/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/products returns 201 with created product")
    void createProduct() throws Exception {
        when(productService.create(any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Test Laptop"));
    }

    @Test
    @DisplayName("POST /api/products returns 400 for invalid body")
    void createProduct_invalid() throws Exception {
        ProductRequest bad = new ProductRequest(); // missing required fields

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bad)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PUT /api/products/{id} returns 200 with updated product")
    void updateProduct() throws Exception {
        ProductResponse updated = sampleResponse();
        updated.setName("Updated Laptop");
        when(productService.update(eq(1L), any())).thenReturn(updated);

        mockMvc.perform(put("/api/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Laptop"));
    }

    @Test
    @DisplayName("DELETE /api/products/{id} returns 204")
    void deleteProduct() throws Exception {
        doNothing().when(productService).delete(1L);

        mockMvc.perform(delete("/api/products/1"))
                .andExpect(status().isNoContent());
    }
}
