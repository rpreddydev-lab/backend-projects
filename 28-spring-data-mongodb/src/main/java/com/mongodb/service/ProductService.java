package com.mongodb.service;

import com.mongodb.dto.AddReviewRequest;
import com.mongodb.dto.CategorySalesResult;
import com.mongodb.dto.CreateProductRequest;
import com.mongodb.model.Category;
import com.mongodb.model.Product;
import com.mongodb.model.Review;
import com.mongodb.model.Tag;
import com.mongodb.repository.ProductRepository;
import com.mongodb.repository.TagRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.*;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.TextCriteria;
import org.springframework.data.mongodb.core.query.TextQuery;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * ProductService — showcases MongoTemplate and MongoRepository side by side.
 *
 * MongoRepository approach:
 *   - Derived query methods (findBy*, countBy*, existsBy*)
 *   - @Query with JSON filter
 *   - Pageable support
 *
 * MongoTemplate approach (lower-level, more control):
 *   - Upsert:          insert OR update in one atomic operation
 *   - findAndModify:   atomic find + update, returns OLD or NEW document
 *   - Aggregation:     $match → $group → $project → $sort pipeline
 *   - TextQuery:       full-text search using the @TextIndexed fields
 *   - Bulk operations, projections
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;
    private final TagRepository tagRepository;
    private final MongoTemplate mongoTemplate;

    public ProductService(ProductRepository productRepository,
                          TagRepository tagRepository,
                          MongoTemplate mongoTemplate) {
        this.productRepository = productRepository;
        this.tagRepository = tagRepository;
        this.mongoTemplate = mongoTemplate;
    }

    // ─── CRUD via MongoRepository ────────────────────────────────────────────

    public Product createProduct(CreateProductRequest req) {
        if (productRepository.existsBySku(req.getSku())) {
            throw new IllegalArgumentException("SKU already exists: " + req.getSku());
        }
        Product product = new Product(
                req.getName(), req.getDescription(), req.getSku(),
                req.getPrice(), req.getStock(),
                new Category(req.getCategoryName(), req.getCategoryCode()));
        return productRepository.save(product);
    }

    public Optional<Product> findById(String id) {
        return productRepository.findById(id);
    }

    public Optional<Product> findBySku(String sku) {
        return productRepository.findBySku(sku);
    }

    public Page<Product> findAll(Pageable pageable) {
        return productRepository.findAll(pageable);
    }

    public Page<Product> findByCategory(String categoryCode, Pageable pageable) {
        return productRepository.findByCategoryCode(categoryCode, pageable);
    }

    public List<Product> findByPriceRange(BigDecimal min, BigDecimal max) {
        return productRepository.findByPriceBetween(min, max);
    }

    public List<Product> findLowStock(int threshold) {
        return productRepository.findByStockLessThan(threshold);
    }

    public List<Product> findAffordableInStock(BigDecimal maxPrice) {
        return productRepository.findAffordableInStock(maxPrice);
    }

    public List<Product> findByMinReviewRating(int minRating) {
        return productRepository.findByMinReviewRating(minRating);
    }

    // ─── Add review (embedded sub-document) ──────────────────────────────────

    public Product addReview(String productId, AddReviewRequest req) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        product.addReview(new Review(req.getAuthorEmail(), req.getAuthorName(),
                req.getRating(), req.getComment()));
        return productRepository.save(product);
    }

    // ─── Tag management (@DBRef) ──────────────────────────────────────────────

    public Product addTag(String productId, String tagSlug) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        Tag tag = tagRepository.findBySlug(tagSlug)
                .orElseThrow(() -> new IllegalArgumentException("Tag not found: " + tagSlug));
        product.addTag(tag);
        return productRepository.save(product);
    }

    // ─── MongoTemplate: upsert ────────────────────────────────────────────────

    /**
     * Upsert: update stock for a SKU, or insert the document if not present.
     *
     * upsert() is atomic — avoids a find-then-save race condition.
     */
    public void upsertStock(String sku, int newStock) {
        Query query = new Query(Criteria.where("sku").is(sku));
        Update update = new Update()
                .set("stock", newStock)
                .currentDate("updatedAt");
        mongoTemplate.upsert(query, update, Product.class);
        log.debug("Upserted stock for sku={} to {}", sku, newStock);
    }

    // ─── MongoTemplate: findAndModify ─────────────────────────────────────────

    /**
     * Atomically decrement stock by the given quantity and return the UPDATED document.
     *
     * findAndModify with returnNew=true returns the post-update state,
     * which is useful for checking whether stock went below zero.
     */
    public Optional<Product> decrementStock(String sku, int quantity) {
        Query query = new Query(
                Criteria.where("sku").is(sku).and("stock").gte(quantity));
        Update update = new Update().inc("stock", -quantity);
        FindAndModifyOptions options = FindAndModifyOptions.options().returnNew(true);
        Product updated = mongoTemplate.findAndModify(query, update, options, Product.class);
        return Optional.ofNullable(updated);
    }

    // ─── MongoTemplate: full-text search ─────────────────────────────────────

    /**
     * Full-text search using the @TextIndexed fields (name, description).
     *
     * TextQuery wraps a TextCriteria and adds relevance-score sorting
     * so the best matches come first.
     *
     * Requires: a text index on the collection (created by @TextIndexed +
     * auto-index-creation: true).
     */
    public List<Product> textSearch(String searchTerm) {
        TextCriteria textCriteria = TextCriteria.forDefaultLanguage().matchingAny(searchTerm);
        Query query = TextQuery.queryText(textCriteria).sortByScore();
        return mongoTemplate.find(query, Product.class);
    }

    // ─── MongoTemplate: aggregation pipeline ─────────────────────────────────

    /**
     * Aggregation: group products by category, compute stats per category.
     *
     * Pipeline stages:
     *   $match  → only active products
     *   $group  → by category.code, accumulate count, sum, avg, min, max
     *   $project → rename _id → categoryCode
     *   $sort   → by totalProducts descending
     */
    public List<CategorySalesResult> aggregateCategoryStats() {
        MatchOperation match = Aggregation.match(Criteria.where("active").is(true));

        GroupOperation group = Aggregation.group("category.code")
                .count().as("totalProducts")
                .sum(ArithmeticOperators.Multiply.valueOf("price").multiplyBy("stock"))
                    .as("totalStockValue")
                .avg("price").as("averagePrice")
                .min("price").as("minPrice")
                .max("price").as("maxPrice");

        ProjectionOperation project = Aggregation.project()
                .and("_id").as("categoryCode")
                .andInclude("totalProducts", "totalStockValue",
                            "averagePrice", "minPrice", "maxPrice");

        SortOperation sort = Aggregation.sort(
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC, "totalProducts"));

        Aggregation aggregation = Aggregation.newAggregation(match, group, project, sort);
        AggregationResults<CategorySalesResult> results =
                mongoTemplate.aggregate(aggregation, "products", CategorySalesResult.class);

        return results.getMappedResults();
    }

    /**
     * Aggregation: top N most expensive products per category.
     *
     * Pipeline: $match(active) → $sort(price desc) → $group($push first N)
     * Simpler approach: $sort then $group with $first to get top-1 per category.
     */
    public List<Product> findMostExpensivePerCategory() {
        SortOperation sort = Aggregation.sort(
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC, "price"));

        GroupOperation group = Aggregation.group("category.code")
                .first(Aggregation.ROOT).as("product");

        ProjectionOperation project = Aggregation.project()
                .andExpression("product.name").as("name")
                .andExpression("product.sku").as("sku")
                .andExpression("product.price").as("price")
                .andExpression("product.category").as("category")
                .andExpression("product.stock").as("stock")
                .andExpression("product.active").as("active");

        Aggregation agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("active").is(true)),
                sort, group, project);

        return mongoTemplate.aggregate(agg, "products", Product.class).getMappedResults();
    }

    // ─── Bulk delete ──────────────────────────────────────────────────────────

    public long deleteByCategory(String categoryCode) {
        Query query = new Query(Criteria.where("category.code").is(categoryCode));
        return mongoTemplate.remove(query, Product.class).getDeletedCount();
    }
}
