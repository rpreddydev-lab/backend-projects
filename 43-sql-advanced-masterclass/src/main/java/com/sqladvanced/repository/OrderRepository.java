package com.sqladvanced.repository;

import com.sqladvanced.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    Page<Order> findByStatus(String status, Pageable pageable);

    Page<Order> findByCustomerId(Long customerId, Pageable pageable);

    @Query("SELECT o FROM Order o WHERE o.orderDate BETWEEN :from AND :to ORDER BY o.orderDate DESC")
    List<Order> findOrdersBetweenDates(
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    /** Aggregate: total revenue grouped by status */
    @Query("""
            SELECT o.status, COUNT(o), SUM(o.totalAmount)
            FROM Order o
            GROUP BY o.status
            ORDER BY SUM(o.totalAmount) DESC
            """)
    List<Object[]> findRevenueSummaryByStatus();

    /** Above-average orders per customer */
    @Query("""
            SELECT o FROM Order o
            WHERE o.totalAmount > (
                SELECT AVG(o2.totalAmount) FROM Order o2
                WHERE o2.customerId = o.customerId
            )
            ORDER BY o.customerId, o.totalAmount DESC
            """)
    List<Order> findAboveAverageOrdersPerCustomer();

    /** CTE-style native: customer lifetime value */
    @Query(value = """
            WITH customer_stats AS (
                SELECT customer_id,
                       COUNT(*) AS order_count,
                       SUM(total_amount) AS lifetime_value,
                       AVG(total_amount) AS avg_order_value,
                       MAX(order_date) AS last_order_date
                FROM orders
                GROUP BY customer_id
            )
            SELECT * FROM customer_stats
            ORDER BY lifetime_value DESC
            """, nativeQuery = true)
    List<Object[]> findCustomerLifetimeValueCTE();

    @Query("SELECT SUM(o.totalAmount) FROM Order o WHERE o.customerId = :customerId")
    java.math.BigDecimal sumTotalAmountByCustomerId(@org.springframework.data.repository.query.Param("customerId") Long customerId);
}
