package com.openapi.service;

import com.openapi.domain.Product;
import com.openapi.dto.ProductRequest;
import com.openapi.dto.ProductResponse;
import com.openapi.repository.ProductRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository repo;

    public ProductService(ProductRepository repo) { this.repo = repo; }

    public List<ProductResponse> findAll() {
        return repo.findAll().stream().map(ProductResponse::from).collect(Collectors.toList());
    }

    public ProductResponse findById(Long id) {
        return ProductResponse.from(getOrThrow(id));
    }

    public ProductResponse findBySku(String sku) {
        return repo.findBySku(sku)
                .map(ProductResponse::from)
                .orElseThrow(() -> new EntityNotFoundException("Product not found with SKU: " + sku));
    }

    public List<ProductResponse> findByCategory(String category) {
        return repo.findByCategory(category).stream().map(ProductResponse::from).collect(Collectors.toList());
    }

    public List<ProductResponse> findActive() {
        return repo.findByActiveTrue().stream().map(ProductResponse::from).collect(Collectors.toList());
    }

    @Transactional
    public ProductResponse create(ProductRequest req) {
        if (repo.existsBySku(req.getSku())) {
            throw new IllegalArgumentException("SKU already exists: " + req.getSku());
        }
        Product p = new Product(req.getName(), req.getDescription(), req.getSku(),
                req.getPrice(), req.getStockQuantity(), req.getCategory());
        p.setActive(req.isActive());
        return ProductResponse.from(repo.save(p));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest req) {
        Product p = getOrThrow(id);
        if (!p.getSku().equals(req.getSku()) && repo.existsBySku(req.getSku())) {
            throw new IllegalArgumentException("SKU already exists: " + req.getSku());
        }
        p.setName(req.getName());
        p.setDescription(req.getDescription());
        p.setSku(req.getSku());
        p.setPrice(req.getPrice());
        p.setStockQuantity(req.getStockQuantity());
        p.setCategory(req.getCategory());
        p.setActive(req.isActive());
        return ProductResponse.from(repo.save(p));
    }

    @Transactional
    public void delete(Long id) {
        if (!repo.existsById(id)) throw new EntityNotFoundException("Product not found: " + id);
        repo.deleteById(id);
    }

    public Product getOrThrow(Long id) {
        return repo.findById(id).orElseThrow(() -> new EntityNotFoundException("Product not found: " + id));
    }
}
