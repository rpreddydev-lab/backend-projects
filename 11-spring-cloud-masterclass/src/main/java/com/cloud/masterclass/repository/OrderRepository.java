package com.cloud.masterclass.repository;

import com.cloud.masterclass.model.Order;
import com.cloud.masterclass.model.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Order}.
 *
 * <p>In AWS production this connects to <strong>Amazon RDS PostgreSQL</strong>
 * via the {@code aws} Spring profile. Connection pooling is managed by HikariCP
 * which is configured in {@code application-aws.properties}.
 *
 * <p>Key JPA concepts demonstrated:
 * <ul>
 *   <li>Derived query methods (Spring generates SQL automatically)</li>
 *   <li>Custom JPQL with {@code @Query}</li>
 *   <li>Pagination with {@link Page} + {@link Pageable}</li>
 *   <li>Projection queries for lightweight reads</li>
 * </ul>
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    // -----------------------------------------------------------------
    // Derived query methods — Spring Data generates SQL from method names
    // -----------------------------------------------------------------

    /** Find by the immutable external reference (UUID) */
    Optional<Order> findByOrderReference(String orderReference);

    /** All orders for a given customer, newest first */
    List<Order> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    /** All orders in a given status */
    List<Order> findByStatus(OrderStatus status);

    /** Paginated orders for a customer */
    Page<Order> findByCustomerId(String customerId, Pageable pageable);

    // -----------------------------------------------------------------
    // Custom JPQL queries
    // -----------------------------------------------------------------

    /**
     * Count orders by status — used by the metrics dashboard.
     */
    @Query("SELECT o.status, COUNT(o) FROM Order o GROUP BY o.status")
    List<Object[]> countOrdersByStatus();

    /**
     * Find orders created within a time window — useful for monitoring/alerting.
     */
    @Query("SELECT o FROM Order o WHERE o.createdAt BETWEEN :from AND :to ORDER BY o.createdAt DESC")
    List<Order> findOrdersBetween(@Param("from") Instant from, @Param("to") Instant to);

    /**
     * Find orders that have no invoice uploaded to S3 yet.
     * Used by the scheduled invoice-upload job.
     */
    @Query("SELECT o FROM Order o WHERE o.invoiceS3Key IS NULL AND o.status = 'CONFIRMED'")
    List<Order> findConfirmedOrdersWithoutInvoice();

    /**
     * Find orders that are stuck in PROCESSING for too long — for alerting via SNS.
     */
    @Query("SELECT o FROM Order o WHERE o.status = 'PROCESSING' AND o.updatedAt < :threshold")
    List<Order> findStuckProcessingOrders(@Param("threshold") Instant threshold);
}
