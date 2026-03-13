package com.restbestpractices.service;

import com.restbestpractices.dto.ProductDto;
import com.restbestpractices.entity.Product;
import com.restbestpractices.exception.ResourceNotFoundException;
import com.restbestpractices.mapper.ProductMapper;
import com.restbestpractices.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository repository;
    private final ProductMapper mapper;

    public Page<ProductDto> findAll(Pageable pageable) {
        return repository.findAll(pageable).map(mapper::toDto);
    }

    public Page<ProductDto> search(String category, BigDecimal minPrice, BigDecimal maxPrice, Pageable pageable) {
        return repository.search(category, minPrice, maxPrice, pageable).map(mapper::toDto);
    }

    public ProductDto findById(Long id) {
        return mapper.toDto(getOrThrow(id));
    }

    @Transactional
    public ProductDto create(ProductDto dto) {
        Product saved = repository.save(mapper.toEntity(dto));
        return mapper.toDto(saved);
    }

    @Transactional
    public ProductDto update(Long id, ProductDto dto) {
        Product existing = getOrThrow(id);
        mapper.updateEntityFromDto(dto, existing);
        return mapper.toDto(repository.save(existing));
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) throw new ResourceNotFoundException("Product", id);
        repository.deleteById(id);
    }

    private Product getOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }
}
