package com.mongodb.repository;

import com.mongodb.model.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * ProductRepository — demonstrates MongoRepository query methods:
 *
 * 1. Derived queries: Spring Data parses the method name into a MongoDB query.
 *    e.g. findByCategoryCode → { "category.code": code }
 *
 * 2. @Query annotation: raw JSON filter expression.
 *    Useful for complex queries that derived method names cannot express.
 *    ?0, ?1 → positional parameters.
 *
 * 3. Pagination via Pageable: returns a Page<Product> with total count.
 *
 * 4. Dot-notation for embedded fields: category.code, category.name.
 */
@Repository
public interface ProductRepository extends MongoRepository<Product, String> {

    // ─── Derived queries ──────────────────────────────────────────────────────

    Optional<Product> findBySku(String sku);

    List<Product> findByActiveTrue();

    List<Product> findByCategoryCode(String categoryCode);

    List<Product> findByCategoryCodeAndActiveTrue(String categoryCode);

    List<Product> findByPriceBetween(BigDecimal min, BigDecimal max);

    List<Product> findByStockLessThan(int threshold);

    List<Product> findByStockGreaterThanEqual(int minStock);

    Page<Product> findByCategoryCode(String categoryCode, Pageable pageable);

    Page<Product> findByActiveTrue(Pageable pageable);

    // Order by price descending
    List<Product> findByCategoryCodeOrderByPriceDesc(String categoryCode);

    // ─── @Query annotations ──────────────────────────────────────────────────

    /**
     * Find products whose price is less than or equal to the given value
     * AND stock is greater than zero — using raw JSON filter.
     */
    @Query("{ 'price': { $lte: ?0 }, 'stock': { $gt: 0 }, 'active': true }")
    List<Product> findAffordableInStock(BigDecimal maxPrice);

    /**
     * Find products matching a category code with price in a range.
     * Demonstrates multiple filter conditions in @Query.
     */
    @Query("{ 'category.code': ?0, 'price': { $gte: ?1, $lte: ?2 } }")
    List<Product> findByCategoryAndPriceRange(String categoryCode,
                                               BigDecimal minPrice,
                                               BigDecimal maxPrice);

    /**
     * Find products that have at least one review with the given rating.
     * Uses $elemMatch to query inside embedded array.
     */
    @Query("{ 'reviews': { $elemMatch: { 'rating': { $gte: ?0 } } } }")
    List<Product> findByMinReviewRating(int minRating);

    /**
     * Count products in a category.
     */
    long countByCategoryCode(String categoryCode);

    /**
     * Existence check by SKU.
     */
    boolean existsBySku(String sku);
}
