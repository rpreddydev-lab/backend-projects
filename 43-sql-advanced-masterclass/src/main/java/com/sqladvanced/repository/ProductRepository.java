package com.sqladvanced.repository;

import com.sqladvanced.dto.CategoryStatsDto;
import com.sqladvanced.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    Page<Product> findByCategory(String category, Pageable pageable);

    Page<Product> findByPriceBetween(BigDecimal min, BigDecimal max, Pageable pageable);

    /** Class-based projection via JPQL constructor expression */
    @Query("""
            SELECT new com.sqladvanced.dto.CategoryStatsDto(
                p.category,
                COUNT(p),
                MIN(p.price),
                MAX(p.price),
                AVG(p.price),
                SUM(p.stock)
            )
            FROM Product p
            GROUP BY p.category
            ORDER BY COUNT(p) DESC
            """)
    List<CategoryStatsDto> findCategoryStats();

    /** Running total via native SQL window function */
    @Query(value = """
            SELECT o.id AS order_id,
                   p.name AS product_name,
                   p.category,
                   o.total_amount AS order_amount,
                   SUM(o.total_amount) OVER (ORDER BY o.order_date, o.id) AS running_total,
                   ROW_NUMBER() OVER (ORDER BY o.order_date, o.id) AS row_num
            FROM orders o
            JOIN products p ON p.id = o.product_id
            ORDER BY o.order_date, o.id
            """, nativeQuery = true)
    List<Object[]> findRunningTotalsRaw();

    /**
     * CTE — find top 5 products by total revenue using a Common Table Expression.
     * H2 with MODE=PostgreSQL supports WITH syntax.
     */
    @Query(value = """
            WITH product_revenue AS (
                SELECT p.id,
                       p.name,
                       p.category,
                       SUM(o.total_amount) AS total_revenue,
                       COUNT(o.id) AS order_count
                FROM products p
                JOIN orders o ON o.product_id = p.id
                GROUP BY p.id, p.name, p.category
            )
            SELECT id, name, category, total_revenue, order_count
            FROM product_revenue
            ORDER BY total_revenue DESC
            LIMIT 5
            """, nativeQuery = true)
    List<Object[]> findTopProductsByRevenueCTE();

    /** NTILE for percentile bucketing of products by price */
    @Query(value = """
            SELECT id, name, category, price,
                   NTILE(4) OVER (ORDER BY price) AS price_quartile
            FROM products
            ORDER BY price_quartile, price
            """, nativeQuery = true)
    List<Object[]> findProductPriceNtile();

    /** Full-text style: search by name containing keyword */
    List<Product> findByNameContainingIgnoreCase(String keyword);

    /** Modifying: bulk price update for a category */
    @Modifying
    @Query("UPDATE Product p SET p.price = p.price * (1 + :pctIncrease / 100.0) WHERE p.category = :category")
    int adjustPriceByCategory(@Param("category") String category, @Param("pctIncrease") BigDecimal pctIncrease);
}
