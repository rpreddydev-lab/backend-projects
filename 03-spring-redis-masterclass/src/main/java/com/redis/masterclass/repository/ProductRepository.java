package com.redis.masterclass.repository;

import com.redis.masterclass.repository.entity.ProductRedisEntity;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * ProductRepository — Concept: Spring Data Redis Repository Abstraction
 *
 * Spring Data Redis provides a JPA-style repository abstraction backed by
 * Redis Hashes. Entities annotated with @RedisHash are stored as:
 *
 *   Hash key:   masterclass:products:<id>
 *   Fields:     id, name, category, price, stock, … (one field per property)
 *
 * Secondary indexes (declared with @Indexed on entity fields) are maintained
 * as a Set of ids:
 *
 *   masterclass:products:category:<value>   → Set{id1, id2, …}
 *   masterclass:products:name:<value>       → Set{id1, …}
 *
 * Spring Data Redis translates derived query method names into SMEMBERS +
 * HGETALL calls at runtime — no implementation needed.
 *
 * Concept: Repository Pattern
 *  Separates domain logic from persistence details. Services depend on the
 *  repository interface; swapping the backing store requires no changes to
 *  service code.
 *
 * Derived query methods use the Spring Data naming convention:
 *   findBy<Field>  → lookup secondary index Set → HGETALL each matched id
 *   countBy<Field> → SCARD on secondary index Set
 */
@Repository
public interface ProductRepository extends CrudRepository<ProductRedisEntity, String> {

    /**
     * Find all products with a given category.
     * Requires @Indexed on ProductRedisEntity.category.
     * Executes: SMEMBERS masterclass:products:category:<category> → HGETALL each id.
     */
    List<ProductRedisEntity> findByCategory(String category);

    /**
     * Find all products with a given name.
     * Requires @Indexed on ProductRedisEntity.name.
     */
    List<ProductRedisEntity> findByName(String name);

    /**
     * Count how many products exist in a category.
     * Executes: SCARD masterclass:products:category:<category>.
     */
    long countByCategory(String category);
}
