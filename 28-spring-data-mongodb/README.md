# 28 — Spring Data MongoDB Masterclass

## What & Why

| Question | Answer |
|----------|--------|
| **What is this project?** | A comprehensive guide to Spring Data MongoDB — covering document modeling, embedded vs referenced documents, indexing, query derivation, `@Query`, `MongoTemplate`, full-text search, aggregation pipelines, and auditing. |
| **Why does it matter?** | MongoDB is the most popular NoSQL database. Spring Data MongoDB provides a familiar Spring Data abstraction plus low-level `MongoTemplate` access for complex operations. |
| **Core framework** | Spring Data MongoDB 4.x (`spring-boot-starter-data-mongodb`) |
| **Port** | `8100` |
| **Database** | MongoDB `mongodb-masterclass` (requires running MongoDB on localhost:27017) |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Document Modeling](#document-modeling)
4. [Indexing Strategy](#indexing-strategy)
5. [Embedded vs Referenced Documents](#embedded-vs-referenced-documents)
6. [MongoRepository — Query Methods](#mongorepository--query-methods)
7. [MongoTemplate — Advanced Operations](#mongotemplate--advanced-operations)
8. [Full-Text Search](#full-text-search)
9. [Aggregation Pipelines](#aggregation-pipelines)
10. [MongoDB Auditing](#mongodb-auditing)
11. [Custom Converters](#custom-converters)
12. [API Reference](#api-reference)
13. [Running the Project](#running-the-project)
14. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
HTTP Request
     │
     ▼
┌────────────────────────────────────────────────────┐
│        ProductController / BlogController          │
└──────────────────┬─────────────────────────────────┘
                   │
        ┌──────────▼──────────┐
        │   ProductService    │
        └──────────┬──────────┘
                   │
      ┌────────────┴─────────────┐
      ▼                          ▼
┌──────────────┐        ┌────────────────────┐
│ProductRepo   │        │  MongoTemplate     │
│(MongoRepo)   │        │  (low-level API)   │
│              │        │                    │
│ findBy*      │        │ Upsert             │
│ @Query       │        │ findAndModify      │
│ Pageable     │        │ TextQuery          │
│ Derived Q.   │        │ Aggregation        │
└──────┬───────┘        └────────┬───────────┘
       │                         │
       └────────────┬────────────┘
                    ▼
         ┌──────────────────┐
         │   MongoDB Driver  │
         └──────────────────┘
                    │
         ┌──────────▼──────────┐
         │  MongoDB (27017)    │
         │  products           │
         │  blog_posts         │
         │  tags               │
         └─────────────────────┘
```

---

## Project Structure

```
src/main/java/com/mongodb/
├── model/
│   ├── Product.java          # @Document with full indexing strategy
│   ├── Category.java         # Embedded document
│   ├── Review.java           # Embedded in Product
│   ├── BlogPost.java         # @Document with @TextIndexed
│   └── Tag.java              # @Document — referenced via @DBRef
├── repository/
│   ├── ProductRepository.java    # MongoRepository + @Query
│   ├── BlogPostRepository.java
│   └── TagRepository.java
├── service/
│   ├── ProductService.java   # MongoRepository + MongoTemplate
│   └── BlogService.java
├── controller/
│   ├── ProductController.java
│   ├── BlogController.java
│   └── TagController.java
├── config/
│   └── MongoConverterConfig.java  # Custom read/write converters
└── dto/
    ├── CreateProductRequest.java
    ├── AddReviewRequest.java
    └── CategorySalesResult.java
```

---

## Document Modeling

### @Document Annotation

```java
@Document(collection = "products")
@CompoundIndex(name = "cat_price_idx", def = "{'category.code': 1, 'price': -1}")
public class Product {

    @Id
    private String id;          // maps to MongoDB _id (ObjectId as String)

    @TextIndexed(weight = 3)    // higher weight = more relevance in text search
    @Field("name")
    private String name;

    @TextIndexed                // default weight = 1
    @Field("description")
    private String description;

    @Indexed(unique = true)
    @Field("sku")
    private String sku;

    @Field("price")
    private BigDecimal price;

    /** Embedded document — stored inline in product document */
    @Field("category")
    private Category category;

    /** Embedded list — array of review sub-documents */
    @Field("reviews")
    private List<Review> reviews = new ArrayList<>();

    /** @DBRef — stored as reference to "tags" collection */
    @DBRef
    @Field("tags")
    private List<Tag> tags = new ArrayList<>();

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;
}
```

### MongoDB Document Structure

```json
{
  "_id": "507f1f77bcf86cd799439011",
  "name": "Laptop Pro 15",
  "description": "High-performance laptop",
  "sku": "LAP-PRO-15",
  "price": 1299.99,
  "stock": 50,
  "active": true,
  "category": {
    "code": "electronics",
    "name": "Electronics"
  },
  "reviews": [
    {
      "authorEmail": "user@example.com",
      "authorName": "John",
      "rating": 5,
      "comment": "Excellent product",
      "createdAt": "2025-01-10T10:00:00"
    }
  ],
  "tags": [
    { "$ref": "tags", "$id": "507f1f77bcf86cd799439012" }
  ],
  "createdAt": "2025-01-01T00:00:00",
  "updatedAt": "2025-01-10T10:00:00"
}
```

---

## Indexing Strategy

| Annotation | MongoDB Index | Use Case |
|------------|--------------|----------|
| `@Indexed(unique = true)` | Unique index | Enforce uniqueness on `sku` |
| `@CompoundIndex` | Multi-field index | Query on `category.code` + filter/sort by `price` |
| `@TextIndexed` | Text index | Full-text search across multiple fields |
| `@Indexed` | Standard index | Single-field queries on `active`, `stock` |

### Compound Index

```java
@Document(collection = "products")
@CompoundIndex(name = "cat_price_idx", def = "{'category.code': 1, 'price': -1}")
public class Product { ... }
```

Supports queries like:
- `db.products.find({"category.code": "electronics"}).sort({"price": -1})`
- Range queries on price within a category

### Text Index

```java
@TextIndexed(weight = 3)
private String name;         // 3x relevance weight

@TextIndexed
private String description;  // 1x relevance weight (default)
```

Enables: `db.products.find({ $text: { $search: "laptop pro" } })`

Weight 3 means a match in `name` is 3x more relevant than a match in `description` for score-based sorting.

---

## Embedded vs Referenced Documents

| Aspect | Embedded (`@Field`) | Referenced (`@DBRef`) |
|--------|-------------------|----------------------|
| Storage | Inside parent document | Separate collection |
| Query | Single DB read | N+1 reads (DBRef resolved) |
| Updates | Update parent | Update referenced collection |
| Example | `Category`, `Review` | `Tag` |
| Best for | Read-heavy, small subdocs | Shared references, large data |

### Embedded Document (Category)

```java
// Category is stored inside Product — no separate collection
public class Category {
    private String code;   // "electronics"
    private String name;   // "Electronics"
}
```

### @DBRef (Tag)

```java
@Document(collection = "tags")
public class Tag {
    @Id private String id;
    private String name;   // "laptop"
    private String slug;   // "laptop-slug"
}

// In Product:
@DBRef
private List<Tag> tags;  // stored as { $ref: "tags", $id: ... }
```

> **Performance note:** `@DBRef` requires additional queries to resolve references. For high-traffic reads, consider embedding or using manual references (store the ID and resolve in application code).

---

## MongoRepository — Query Methods

```java
@Repository
public interface ProductRepository extends MongoRepository<Product, String> {

    // ── Derived Queries (Spring Data parses method name) ──────────────────

    Optional<Product> findBySku(String sku);
    // → db.products.find({ "sku": value })

    List<Product> findByCategoryCode(String categoryCode);
    // → db.products.find({ "category.code": value })   ← dot notation!

    List<Product> findByCategoryCodeAndActiveTrue(String categoryCode);
    // → db.products.find({ "category.code": code, "active": true })

    List<Product> findByPriceBetween(BigDecimal min, BigDecimal max);
    // → db.products.find({ "price": { $gte: min, $lte: max } })

    List<Product> findByStockLessThan(int threshold);
    // → db.products.find({ "stock": { $lt: threshold } })

    List<Product> findByCategoryCodeOrderByPriceDesc(String categoryCode);
    // → ... .sort({ "price": -1 })

    Page<Product> findByCategoryCode(String categoryCode, Pageable pageable);
    // → paginated results

    boolean existsBySku(String sku);
    long countByCategoryCode(String categoryCode);

    // ── @Query — Raw JSON Filter ──────────────────────────────────────────

    @Query("{ 'price': { $lte: ?0 }, 'stock': { $gt: 0 }, 'active': true }")
    List<Product> findAffordableInStock(BigDecimal maxPrice);

    @Query("{ 'category.code': ?0, 'price': { $gte: ?1, $lte: ?2 } }")
    List<Product> findByCategoryAndPriceRange(String code, BigDecimal min, BigDecimal max);

    // $elemMatch — query inside an embedded array
    @Query("{ 'reviews': { $elemMatch: { 'rating': { $gte: ?0 } } } }")
    List<Product> findByMinReviewRating(int minRating);
}
```

---

## MongoTemplate — Advanced Operations

### Upsert (Insert or Update)

```java
// Find product by SKU; if not found, insert it
public Product upsertProduct(String sku, BigDecimal price) {
    Query query = new Query(Criteria.where("sku").is(sku));
    Update update = new Update()
        .set("price", price)
        .setOnInsert("sku", sku)
        .setOnInsert("active", true)
        .currentDate("updatedAt");

    mongoTemplate.upsert(query, update, Product.class);
    return mongoTemplate.findOne(query, Product.class);
}
```

### findAndModify — Atomic Read + Update

```java
// Decrement stock atomically — returns UPDATED document
public Optional<Product> decrementStock(String sku, int quantity) {
    Query query = new Query(
        Criteria.where("sku").is(sku)
                .and("stock").gte(quantity));  // only if enough stock

    Update update = new Update().inc("stock", -quantity);

    FindAndModifyOptions options = FindAndModifyOptions.options()
        .returnNew(true);   // return document AFTER modification

    Product updated = mongoTemplate.findAndModify(query, update, options, Product.class);
    return Optional.ofNullable(updated);
}
```

> **Why `findAndModify`?** It's atomic — no race condition between checking stock and decrementing it. Compare to read → check → update which has a time-of-check to time-of-use (TOCTOU) window.

---

## Full-Text Search

MongoDB text search requires a **text index** on the fields to search. Spring Data's `@TextIndexed` creates this automatically when `auto-index-creation: true`.

```java
public List<Product> textSearch(String searchTerm) {
    TextCriteria textCriteria = TextCriteria
        .forDefaultLanguage()
        .matchingAny(searchTerm);   // OR semantics — any word matches

    Query query = TextQuery.queryText(textCriteria)
        .sortByScore();             // best matches first (by $meta textScore)

    return mongoTemplate.find(query, Product.class);
}
```

### Text Search Features

| Feature | Method | Description |
|---------|--------|-------------|
| Match any word | `matchingAny("laptop pro")` | Documents with "laptop" OR "pro" |
| Match all words | `matchingAll("laptop pro")` | Documents with "laptop" AND "pro" |
| Exact phrase | `matching("\"laptop pro\"")` | Exact phrase match |
| Sort by relevance | `.sortByScore()` | Highest relevance first |

---

## Aggregation Pipelines

```java
public List<CategorySalesResult> aggregateCategoryStats() {

    // Stage 1: $match — filter only active products
    MatchOperation match = Aggregation.match(
        Criteria.where("active").is(true));

    // Stage 2: $group — group by category.code, compute stats
    GroupOperation group = Aggregation.group("category.code")
        .count().as("totalProducts")
        .sum(ArithmeticOperators.Multiply.valueOf("price").multiplyBy("stock"))
            .as("totalStockValue")
        .avg("price").as("averagePrice")
        .min("price").as("minPrice")
        .max("price").as("maxPrice");

    // Stage 3: $project — rename _id to categoryCode
    ProjectionOperation project = Aggregation.project()
        .and("_id").as("categoryCode")
        .andInclude("totalProducts", "totalStockValue", "averagePrice", "minPrice", "maxPrice");

    // Stage 4: $sort — by totalProducts descending
    SortOperation sort = Aggregation.sort(Sort.by(Sort.Direction.DESC, "totalProducts"));

    Aggregation aggregation = Aggregation.newAggregation(match, group, project, sort);

    AggregationResults<CategorySalesResult> results =
        mongoTemplate.aggregate(aggregation, "products", CategorySalesResult.class);

    return results.getMappedResults();
}
```

### Result DTO

```java
public class CategorySalesResult {
    private String categoryCode;
    private long totalProducts;
    private BigDecimal totalStockValue;
    private double averagePrice;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    // getters / setters
}
```

### Aggregation Pipeline Stages

| Stage | Method | Purpose |
|-------|--------|---------|
| `$match` | `Aggregation.match(Criteria)` | Filter documents early |
| `$group` | `Aggregation.group(field)` | Group + accumulate |
| `$project` | `Aggregation.project()` | Shape output fields |
| `$sort` | `Aggregation.sort(Sort)` | Order results |
| `$limit` | `Aggregation.limit(n)` | Take top N |
| `$unwind` | `Aggregation.unwind(field)` | Flatten arrays |
| `$lookup` | `Aggregation.lookup(...)` | Join with another collection |

---

## MongoDB Auditing

```yaml
# application.yml
spring:
  data:
    mongodb:
      auto-index-creation: true
```

```java
@Configuration
@EnableMongoAuditing   // enables @CreatedDate / @LastModifiedDate
public class MongoConfig { }
```

```java
@Document
public class Product {
    @CreatedDate
    private LocalDateTime createdAt;   // set on insert

    @LastModifiedDate
    private LocalDateTime updatedAt;   // updated on every save
}
```

---

## Custom Converters

```java
@Configuration
public class MongoConverterConfig {

    @Bean
    public MongoCustomConversions customConversions() {
        return new MongoCustomConversions(List.of(
            new BigDecimalToDecimal128Converter(),   // Java → MongoDB
            new Decimal128ToBigDecimalConverter()    // MongoDB → Java
        ));
    }

    // Ensures BigDecimal is stored as Decimal128 (not String)
    @WritingConverter
    static class BigDecimalToDecimal128Converter implements Converter<BigDecimal, Decimal128> {
        public Decimal128 convert(BigDecimal source) {
            return new Decimal128(source);
        }
    }

    @ReadingConverter
    static class Decimal128ToBigDecimalConverter implements Converter<Decimal128, BigDecimal> {
        public BigDecimal convert(Decimal128 source) {
            return source.bigDecimalValue();
        }
    }
}
```

---

## API Reference

### Product Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/products` | Create product |
| `GET` | `/api/products` | List all (paginated) |
| `GET` | `/api/products/{id}` | Get by ID |
| `GET` | `/api/products/sku/{sku}` | Get by SKU |
| `GET` | `/api/products/category/{code}` | By category (paginated) |
| `GET` | `/api/products/price-range?min=&max=` | Price range filter |
| `GET` | `/api/products/low-stock?threshold=` | Low stock alert |
| `GET` | `/api/products/affordable?maxPrice=` | In-stock under max price |
| `GET` | `/api/products/search?q=` | Full-text search |
| `GET` | `/api/products/stats/categories` | Category aggregation stats |
| `POST` | `/api/products/{id}/reviews` | Add review |
| `POST` | `/api/products/{id}/tags/{tagSlug}` | Add tag reference |
| `PUT` | `/api/products/{sku}/stock/decrement?qty=` | Atomic stock decrement |
| `DELETE` | `/api/products/category/{code}` | Bulk delete by category |

### cURL Examples

**Create a product:**
```bash
curl -X POST http://localhost:8100/api/products \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Laptop Pro 15",
    "description": "High performance laptop for professionals",
    "sku": "LAP-PRO-15",
    "price": 1299.99,
    "stock": 50,
    "categoryName": "Electronics",
    "categoryCode": "electronics"
  }'
```

**Full-text search:**
```bash
curl "http://localhost:8100/api/products/search?q=laptop%20pro"
```

**Category stats aggregation:**
```bash
curl http://localhost:8100/api/products/stats/categories
```

**Atomic stock decrement:**
```bash
curl -X PUT "http://localhost:8100/api/products/LAP-PRO-15/stock/decrement?qty=5"
```

---

## Running the Project

```bash
# Start MongoDB (using Docker)
docker run -d -p 27017:27017 --name mongodb mongo:7

# Run the application
cd /Users/raygapu/purushotham/projects/28-spring-data-mongodb
./mvnw spring-boot:run
```

Application starts on port **8100**.

---

## Key Learning Points

| Concept | Key Insight |
|---------|-------------|
| **`@Document`** | Marks a class as a MongoDB document. `collection` attribute names the collection (defaults to class name lowercased) |
| **`@Field`** | Maps Java field name to a different MongoDB field name — use for compact field names in DB |
| **Embedded vs `@DBRef`** | Embed small, owned subdocuments (Category, Review). Use `@DBRef` only for truly shared references — it causes extra queries |
| **`@TextIndexed`** | Creates a text index. Only one text index per collection. Weight controls relevance ranking |
| **`@CompoundIndex`** | Index on multiple fields. Field order matters — index supports prefix queries |
| **Derived queries** | Spring Data parses method names using camelCase → dot notation for embedded fields: `findByCategoryCode` → `{ "category.code": value }` |
| **`@Query` JSON filter** | `?0`, `?1`... are positional parameters. Supports all MongoDB operators (`$lte`, `$gt`, `$elemMatch`, etc.) |
| **`MongoTemplate`** | Lower-level API for operations not expressible via repositories: aggregation, `findAndModify`, `upsert`, projections |
| **`findAndModify`** | Atomically reads + modifies a document. Returns old or new document depending on `returnNew()` option — no race condition |
| **Aggregation pipeline** | `$match` early to reduce documents, `$group` to accumulate, `$project` to shape, `$sort` to order |
| **`TextQuery.sortByScore()`** | Sorts results by `$meta: "textScore"` — highest relevance match first |
| **Custom converters** | Register `@WritingConverter` / `@ReadingConverter` via `MongoCustomConversions` for types MongoDB doesn't handle natively (e.g., `BigDecimal` → `Decimal128`) |
| **`auto-index-creation: true`** | Automatically creates indexes declared via annotations on startup. Disable in production (use migrations instead) |
