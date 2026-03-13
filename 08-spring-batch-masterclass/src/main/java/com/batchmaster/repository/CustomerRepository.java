package com.batchmaster.repository;

import com.batchmaster.domain.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByEmail(String email);

    boolean existsByEmail(String email);

    List<Customer> findByTier(String tier);

    List<Customer> findByStatus(String status);

    Page<Customer> findByStatus(String status, Pageable pageable);

    List<Customer> findByCountry(String country);

    Page<Customer> findByCountry(String country, Pageable pageable);

    @Modifying
    @Query("UPDATE Customer c SET c.tier = :tier WHERE c.id = :id")
    int updateTierById(@Param("id") Long id, @Param("tier") String tier);

    @Query("SELECT COUNT(c) FROM Customer c WHERE c.tier = :tier")
    long countByTier(@Param("tier") String tier);

    @Query("SELECT c FROM Customer c WHERE c.status = 'ACTIVE' ORDER BY c.totalPurchases DESC")
    Page<Customer> findTopCustomersByPurchases(Pageable pageable);
}
