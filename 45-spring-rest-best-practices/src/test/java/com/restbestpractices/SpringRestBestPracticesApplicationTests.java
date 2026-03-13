package com.restbestpractices;

import com.restbestpractices.dto.ProductDto;
import com.restbestpractices.service.ProductService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SpringRestBestPracticesApplicationTests {

    @Autowired MockMvc mockMvc;
    @Autowired ProductService productService;

    @Test
    @Order(1)
    void contextLoads() { assertThat(productService).isNotNull(); }

    /* ---- Service layer ---- */
    @Test @Order(2)
    void service_create_and_findById() {
        ProductDto dto = ProductDto.builder().name("TestProd").category("Test")
                .price(new BigDecimal("10.00")).stock(5).build();
        ProductDto created = productService.create(dto);
        assertThat(created.getId()).isNotNull();
        assertThat(productService.findById(created.getId()).getName()).isEqualTo("TestProd");
    }

    @Test @Order(3)
    void service_pagination_works() {
        // Seed some data
        for (int i = 1; i <= 5; i++) {
            productService.create(ProductDto.builder().name("Item" + i)
                    .category("Cat").price(BigDecimal.TEN).stock(i).build());
        }
        Page<ProductDto> page = productService.findAll(PageRequest.of(0, 3));
        assertThat(page.getSize()).isEqualTo(3);
        assertThat(page.getTotalElements()).isGreaterThanOrEqualTo(5);
    }

    @Test @Order(4)
    void service_update_partial() {
        ProductDto dto = ProductDto.builder().name("Orig").category("C").price(BigDecimal.ONE).stock(1).build();
        ProductDto created = productService.create(dto);
        ProductDto patch = ProductDto.builder().price(new BigDecimal("99.00")).build();
        ProductDto updated = productService.update(created.getId(), patch);
        assertThat(updated.getPrice()).isEqualByComparingTo("99.00");
        assertThat(updated.getName()).isEqualTo("Orig"); // name unchanged
    }

    @Test @Order(5)
    void service_delete() {
        ProductDto dto = ProductDto.builder().name("Del").category("C").price(BigDecimal.ONE).stock(0).build();
        ProductDto created = productService.create(dto);
        productService.delete(created.getId());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> productService.findById(created.getId()))
                .isInstanceOf(com.restbestpractices.exception.ResourceNotFoundException.class);
    }

    /* ---- REST API v1 ---- */
    @Test @Order(6)
    void v1_createProduct() throws Exception {
        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"MacBook","category":"Laptops","price":2499.99,"stock":10}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("MacBook"));
    }

    @Test @Order(7)
    void v1_createProduct_withIdempotencyKey() throws Exception {
        String body = """
                {"name":"UniquePhone","category":"Phones","price":999.00,"stock":5}
                """;
        // First call — creates
        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "key-abc-123")
                        .content(body))
                .andExpect(status().isCreated());

        // Second call with same key — returns cached 200
        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "key-abc-123")
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test @Order(8)
    void v1_getById_hasEtag() throws Exception {
        // Create a product first
        String result = mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"ETagTest","category":"Test","price":1.00,"stock":1}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Parse id from response
        Long id = new com.fasterxml.jackson.databind.ObjectMapper().readTree(result).get("id").asLong();
        mockMvc.perform(get("/api/v1/products/" + id))
                .andExpect(status().isOk())
                .andExpect(header().exists("ETag"));
    }

    @Test @Order(9)
    void v1_validation_rejectsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","category":"","price":-1.00}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Validation Error"));
    }

    @Test @Order(10)
    void v1_notFound_returnsProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/products/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }

    @Test @Order(11)
    void v1_list_hasXTotalCountHeader() throws Exception {
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Total-Count"));
    }

    /* ---- REST API v2 HATEOAS ---- */
    @Test @Order(12)
    void v2_getById_hasHateoasLinks() throws Exception {
        // Seed data
        ProductDto dto = productService.create(ProductDto.builder()
                .name("HateoasProd").category("Tech").price(BigDecimal.TEN).stock(1).build());

        mockMvc.perform(get("/api/v2/products/" + dto.getId())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.self").exists())
                .andExpect(jsonPath("$._links.products").exists())
                .andExpect(jsonPath("$._links.update").exists())
                .andExpect(jsonPath("$._links.delete").exists());
    }

    @Test @Order(13)
    void v2_list_hasCollectionLinks() throws Exception {
        mockMvc.perform(get("/api/v2/products")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.self").exists());
    }
}

