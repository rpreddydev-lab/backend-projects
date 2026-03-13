package com.elasticsearch.repository;

import com.elasticsearch.document.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

import java.util.List;

/**
 * Spring Data Elasticsearch repository for {@link Product}.
 *
 * <p>Derived query methods are translated to Elasticsearch queries automatically.
 */
public interface ProductRepository extends ElasticsearchRepository<Product, String> {

    /** Full-text match on {@code name} field. */
    List<Product> findByName(String name);

    /** Term query on {@code category} keyword field. */
    List<Product> findByCategory(String category);

    /** Term query on {@code available} boolean field. */
    List<Product> findByAvailable(Boolean available);

    /** Range query on {@code price}. */
    List<Product> findByPriceBetween(Double minPrice, Double maxPrice);

    /** Range + term combined. */
    List<Product> findByCategoryAndPriceLessThanEqual(String category, Double maxPrice);

    /** Tag contains (terms query on keyword list). */
    List<Product> findByTagsContaining(String tag);

    /** Rating greater than or equal. */
    List<Product> findByRatingGreaterThanEqual(Double minRating);

    /** Full-text on name with pagination. */
    Page<Product> findByNameContaining(String name, Pageable pageable);

    /** Available products sorted and paged. */
    Page<Product> findByAvailableTrue(Pageable pageable);
}
