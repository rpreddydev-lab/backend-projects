package com.multitenancy.service;

import com.multitenancy.context.TenantContext;
import com.multitenancy.entity.Product;
import com.multitenancy.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

/**
 * Product service — all operations are automatically scoped to the current tenant
 * via TenantContext.getTenantId().
 */
@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> findAll() {
        return productRepository.findByTenantId(currentTenant());
    }

    public Product findById(Long id) {
        return productRepository.findByIdAndTenantId(id, currentTenant())
                .orElseThrow(() -> new NoSuchElementException(
                        "Product " + id + " not found for tenant " + currentTenant()));
    }

    public List<Product> search(String name) {
        return productRepository.findByTenantIdAndNameContainingIgnoreCase(currentTenant(), name);
    }

    @Transactional
    public Product create(String name, String description, Double price, Integer stock) {
        Product p = new Product(name, description, price, stock);
        p.setTenantId(currentTenant());
        return productRepository.save(p);
    }

    @Transactional
    public Product update(Long id, String name, String description, Double price, Integer stock) {
        Product p = findById(id);
        if (name != null) p.setName(name);
        if (description != null) p.setDescription(description);
        if (price != null) p.setPrice(price);
        if (stock != null) p.setStock(stock);
        return productRepository.save(p);
    }

    @Transactional
    public void delete(Long id) {
        if (!productRepository.existsByIdAndTenantId(id, currentTenant())) {
            throw new NoSuchElementException(
                    "Product " + id + " not found for tenant " + currentTenant());
        }
        productRepository.deleteByIdAndTenantId(id, currentTenant());
    }

    public long count() {
        return productRepository.countByTenantId(currentTenant());
    }

    private String currentTenant() {
        String tenant = TenantContext.getTenantId();
        if (tenant == null || tenant.isBlank()) {
            throw new IllegalStateException("No tenant set in TenantContext");
        }
        return tenant;
    }
}
