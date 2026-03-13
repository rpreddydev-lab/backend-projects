package com.reportmaster.repository;

import com.reportmaster.domain.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    Page<Order> findByStatus(String status, Pageable pageable);

    Page<Order> findByShippingCountry(String country, Pageable pageable);

    @Query("SELECT o FROM Order o WHERE " +
           "(:status IS NULL OR o.status = :status) AND " +
           "(:category IS NULL OR o.category = :category) AND " +
           "(:country IS NULL OR o.shippingCountry = :country) AND " +
           "(:from IS NULL OR o.orderDate >= :from) AND " +
           "(:to IS NULL OR o.orderDate <= :to)")
    Page<Order> findWithFilters(@Param("status") String status,
                                @Param("category") String category,
                                @Param("country") String country,
                                @Param("from") LocalDate from,
                                @Param("to") LocalDate to,
                                Pageable pageable);
}
