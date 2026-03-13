package com.multitenancy.repository;

import com.multitenancy.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    List<Customer> findByTenantId(String tenantId);

    Optional<Customer> findByIdAndTenantId(Long id, String tenantId);

    boolean existsByIdAndTenantId(Long id, String tenantId);

    boolean existsByEmailAndTenantId(String email, String tenantId);

    void deleteByIdAndTenantId(Long id, String tenantId);
}
