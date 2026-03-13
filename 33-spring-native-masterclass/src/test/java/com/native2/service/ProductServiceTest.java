package com.native2.service;

import com.native2.api.dto.ProductRequest;
import com.native2.api.dto.ProductResponse;
import com.native2.domain.Product;
import com.native2.repository.ProductRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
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

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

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
    @DisplayName("create product stores and returns response")
    void createProduct() {
        ProductResponse resp = productService.create(sampleRequest());
        assertThat(resp.getId()).isNotNull();
        assertThat(resp.getName()).isEqualTo("Test Laptop");
        assertThat(resp.getPrice()).isEqualByComparingTo("999.99");
    }

    @Test
    @DisplayName("findAll returns all saved products")
    void findAll() {
        productService.create(sampleRequest());
        ProductRequest req2 = sampleRequest();
        req2.setName("Another Product");
        productService.create(req2);

        List<ProductResponse> all = productService.findAll();
        assertThat(all).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    @DisplayName("findById returns correct product")
    void findById() {
        ProductResponse created = productService.create(sampleRequest());
        ProductResponse found   = productService.findById(created.getId());
        assertThat(found.getName()).isEqualTo("Test Laptop");
    }

    @Test
    @DisplayName("findById throws EntityNotFoundException for unknown id")
    void findById_notFound() {
        assertThatThrownBy(() -> productService.findById(999_999L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("findByCategory filters correctly")
    void findByCategory() {
        productService.create(sampleRequest());
        ProductRequest other = sampleRequest();
        other.setName("Sofa");
        other.setCategory("Furniture");
        productService.create(other);

        List<ProductResponse> electronics = productService.findByCategory("Electronics");
        assertThat(electronics).allMatch(p -> "Electronics".equals(p.getCategory()));
    }

    @Test
    @DisplayName("update product modifies existing record")
    void updateProduct() {
        ProductResponse created = productService.create(sampleRequest());
        ProductRequest updateReq = sampleRequest();
        updateReq.setName("Updated Laptop");
        updateReq.setPrice(new BigDecimal("1199.00"));

        ProductResponse updated = productService.update(created.getId(), updateReq);
        assertThat(updated.getName()).isEqualTo("Updated Laptop");
        assertThat(updated.getPrice()).isEqualByComparingTo("1199.00");
    }

    @Test
    @DisplayName("delete removes the product")
    void deleteProduct() {
        ProductResponse created = productService.create(sampleRequest());
        productService.delete(created.getId());
        assertThat(productRepository.existsById(created.getId())).isFalse();
    }

    @Test
    @DisplayName("delete throws EntityNotFoundException for unknown id")
    void delete_notFound() {
        assertThatThrownBy(() -> productService.delete(999_999L))
                .isInstanceOf(EntityNotFoundException.class);
    }
}
