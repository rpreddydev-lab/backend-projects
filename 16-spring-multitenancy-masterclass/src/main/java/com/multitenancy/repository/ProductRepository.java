package com.multitenancy.repository;

import com.multitenancy.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByTenantId(String tenantId);

    Optional<Product> findByIdAndTenantId(Long id, String tenantId);

    List<Product> findByTenantIdAndNameContainingIgnoreCase(String tenantId, String name);

    boolean existsByIdAndTenantId(Long id, String tenantId);

    void deleteByIdAndTenantId(Long id, String tenantId);

    @Query("SELECT COUNT(p) FROM Product p WHERE p.tenantId = :tenantId")
    long countByTenantId(@Param("tenantId") String tenantId);
}
