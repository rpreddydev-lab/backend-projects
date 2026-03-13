package com.openapi.service;

import com.openapi.dto.ProductRequest;
import com.openapi.dto.ProductResponse;
import com.openapi.repository.ProductRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class ProductServiceTest {

    @Autowired ProductService productService;
    @Autowired ProductRepository productRepository;

    private ProductRequest req(String sku) {
        ProductRequest r = new ProductRequest();
        r.setName("Test Product");
        r.setDescription("Description");
        r.setSku(sku);
        r.setPrice(new BigDecimal("29.99"));
        r.setStockQuantity(50);
        r.setCategory("Electronics");
        return r;
    }

    @Test @DisplayName("create product and findById")
    void createAndFindById() {
        ProductResponse created = productService.create(req("SKU-001"));
        assertThat(created.getId()).isNotNull();
        assertThat(created.getSku()).isEqualTo("SKU-001");

        ProductResponse found = productService.findById(created.getId());
        assertThat(found.getName()).isEqualTo("Test Product");
    }

    @Test @DisplayName("findBySku returns correct product")
    void findBySku() {
        productService.create(req("SKU-002"));
        ProductResponse found = productService.findBySku("SKU-002");
        assertThat(found.getSku()).isEqualTo("SKU-002");
    }

    @Test @DisplayName("duplicate SKU throws IllegalArgumentException")
    void duplicateSku() {
        productService.create(req("SKU-DUP"));
        assertThatThrownBy(() -> productService.create(req("SKU-DUP")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SKU-DUP");
    }

    @Test @DisplayName("findByCategory returns matching products")
    void findByCategory() {
        productService.create(req("SKU-C1"));
        ProductRequest other = req("SKU-C2");
        other.setCategory("Furniture");
        productService.create(other);

        List<ProductResponse> electronics = productService.findByCategory("Electronics");
        assertThat(electronics).allMatch(p -> "Electronics".equals(p.getCategory()));
    }

    @Test @DisplayName("findActive returns only active products")
    void findActive() {
        productService.create(req("SKU-A1"));
        ProductRequest inactive = req("SKU-A2");
        inactive.setActive(false);
        productService.create(inactive);

        List<ProductResponse> active = productService.findActive();
        assertThat(active).allMatch(ProductResponse::isActive);
    }

    @Test @DisplayName("update modifies product fields")
    void update() {
        ProductResponse created = productService.create(req("SKU-UPD"));
        ProductRequest upd = req("SKU-UPD");
        upd.setName("Updated Name");
        upd.setPrice(new BigDecimal("99.00"));

        ProductResponse updated = productService.update(created.getId(), upd);
        assertThat(updated.getName()).isEqualTo("Updated Name");
        assertThat(updated.getPrice()).isEqualByComparingTo("99.00");
    }

    @Test @DisplayName("delete removes product")
    void delete() {
        ProductResponse created = productService.create(req("SKU-DEL"));
        productService.delete(created.getId());
        assertThat(productRepository.existsById(created.getId())).isFalse();
    }

    @Test @DisplayName("findById throws EntityNotFoundException for unknown id")
    void findById_notFound() {
        assertThatThrownBy(() -> productService.findById(999_999L))
                .isInstanceOf(EntityNotFoundException.class);
    }
}
