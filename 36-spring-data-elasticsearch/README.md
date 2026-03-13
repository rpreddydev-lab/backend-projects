# 36 — Spring Data Elasticsearch

> **Full-text search with Elasticsearch** — `@Document` mapping, `@Field` types, `@MultiField`, `ElasticsearchRepository` derived queries, `NativeQuery` with multi-match/bool/range, terms aggregations, bulk indexing, highlighting, and pagination.

---

## What & Why

| Aspect | Detail |
|--------|--------|
| **Spring Boot** | 3.2.3 |
| **Java** | 21 |
| **Server port** | 8108 |
| **Elasticsearch** | localhost:9200 (start with Docker) |
| **Key dependency** | `spring-boot-starter-data-elasticsearch` (Elasticsearch Java client 8.x) |
| **Why it matters** | Elasticsearch enables full-text search, fuzzy matching, aggregations, and geo-search at a scale not achievable with SQL `LIKE` queries |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Document Mapping — @Document and @Field](#document-mapping--document-and-field)
4. [ProductRepository — Derived Queries](#productrepository--derived-queries)
5. [NativeQuery — Full-Text and Bool Queries](#nativequery--full-text-and-bool-queries)
6. [Aggregations — Terms Bucket Count](#aggregations--terms-bucket-count)
7. [Highlighting — Matched Snippets](#highlighting--matched-snippets)
8. [Bulk Indexing](#bulk-indexing)
9. [Index Management](#index-management)
10. [API Reference](#api-reference)
11. [Running with Docker](#running-with-docker)
12. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
┌─────────────────────────────────────────────────────────────────────┐
│                  Spring Data Elasticsearch Stack                      │
│                                                                       │
│  HTTP :8108                                                           │
│  ┌───────────────────────────────────────────┐                       │
│  │  ProductController                         │                       │
│  │  /api/products/**                          │                       │
│  └──────────────────────┬────────────────────┘                       │
│                          │                                            │
│  ┌───────────────────────▼────────────────────┐                      │
│  │  ProductService                             │                      │
│  │                                             │                      │
│  │  ┌─────────────────────┐  ┌──────────────┐ │                      │
│  │  │  ProductRepository  │  │  Elasticsearch│ │                      │
│  │  │  (derived queries)  │  │  Operations  │ │                      │
│  │  │  findByCategory()   │  │  (NativeQuery│ │                      │
│  │  │  findByPriceBetween │  │   multi-match│ │                      │
│  │  │  findByTagsContain  │  │   bool query │ │                      │
│  │  │  findByAvailableTrue│  │   aggregation│ │                      │
│  │  └─────────┬───────────┘  │   bulkIndex) │ │                      │
│  │            │              └──────┬───────┘ │                      │
│  └────────────┼─────────────────────┼─────────┘                      │
│               │  REST/HTTP          │                                  │
│               └──────────┬──────────┘                                 │
│                           ▼                                            │
│  ┌────────────────────────────────────────────┐                       │
│  │  Elasticsearch :9200                        │                       │
│  │  index: products                            │                       │
│  │  shards: 1, replicas: 0                     │                       │
│  │                                             │                       │
│  │  Mappings:                                  │                       │
│  │    name → text (analyzed) + keyword         │                       │
│  │    description → text                       │                       │
│  │    category → keyword                       │                       │
│  │    price → double                           │                       │
│  │    tags → keyword[]                         │                       │
│  └────────────────────────────────────────────┘                       │
└─────────────────────────────────────────────────────────────────────┘
```

---

## Project Structure

```
36-spring-data-elasticsearch/
├── pom.xml
└── src/main/java/com/elasticsearch/
    ├── SpringDataElasticsearchApplication.java
    ├── document/
    │   └── Product.java             # @Document mapping with @Field, @MultiField
    ├── repository/
    │   └── ProductRepository.java   # ElasticsearchRepository + derived queries
    ├── service/
    │   └── ProductService.java      # CRUD + NativeQuery + aggregations + bulk
    ├── api/
    │   ├── ProductController.java   # REST endpoints
    │   └── GlobalExceptionHandler.java
    └── dto/
        ├── ProductRequest.java      # Java record input DTO
        └── SearchResponse.java      # Generic search result wrapper record
```

---

## Document Mapping — @Document and @Field

```java
@Document(indexName = "products")
@Setting(shards = 1, replicas = 0)
public class Product {

    @Id
    private String id;          // ES _id field; String (ES does not use Long IDs)

    // Multi-field: searchable as TEXT (analyzed), sortable/aggregatable as KEYWORD
    @MultiField(
        mainField = @Field(type = FieldType.Text, analyzer = "standard"),
        otherFields = {
            @InnerField(suffix = "keyword", type = FieldType.Keyword)
        }
    )
    private String name;        // search on: name | sort on: name.keyword

    @Field(type = FieldType.Text, analyzer = "standard")
    private String description; // analyzed for full-text search

    @Field(type = FieldType.Keyword)
    private String category;    // exact match only (not analyzed)

    @Field(type = FieldType.Double)
    private Double price;

    @Field(type = FieldType.Integer)
    private Integer stock;

    @Field(type = FieldType.Keyword)
    private List<String> tags;  // keyword array → terms queries work perfectly

    @Field(type = FieldType.Boolean)
    private Boolean available;

    @Field(type = FieldType.Date, format = DateFormat.date)
    private LocalDate createdDate;

    @Field(type = FieldType.Double)
    private Double rating;
}
```

### Field Type Reference

| `FieldType` | ES mapping type | Use case |
|------------|----------------|----------|
| `Text` | `text` | Full-text search (analyzed/tokenized) |
| `Keyword` | `keyword` | Exact match, sorting, aggregations, terms queries |
| `Double` / `Float` | `double` / `float` | Numeric range queries |
| `Integer` / `Long` | `integer` / `long` | Numeric range queries |
| `Boolean` | `boolean` | Filter queries |
| `Date` | `date` | Date range queries, format controlled by `format` |
| `Nested` | `nested` | Array of objects with independent field correlation |
| `Object` | `object` | Embedded object (flat correlation) |

### @MultiField — Dual Purpose Fields

```
name field in Elasticsearch index:
├── name          → analyzed (tokenized): "Wireless Keyboard" → ["wireless","keyboard"]
│                   Used for: full-text search, fuzzy matching
└── name.keyword  → not analyzed: "Wireless Keyboard" (exact string)
                    Used for: exact match, sort, aggregations
```

---

## ProductRepository — Derived Queries

```java
public interface ProductRepository extends ElasticsearchRepository<Product, String> {

    // Term query on keyword field — exact match
    List<Product> findByCategory(String category);
    // ES: { "term": { "category": "Electronics" } }

    // Range query
    List<Product> findByPriceBetween(Double minPrice, Double maxPrice);
    // ES: { "range": { "price": { "gte": 10.0, "lte": 50.0 } } }

    // Combined term + range
    List<Product> findByCategoryAndPriceLessThanEqual(String category, Double maxPrice);
    // ES: { "bool": { "must": [ term(category), range(price lte) ] } }

    // Terms query on keyword array
    List<Product> findByTagsContaining(String tag);
    // ES: { "term": { "tags": "bluetooth" } }

    // Boolean filter
    List<Product> findByAvailable(Boolean available);
    // ES: { "term": { "available": true } }

    // Numeric range
    List<Product> findByRatingGreaterThanEqual(Double minRating);
    // ES: { "range": { "rating": { "gte": 4.0 } } }

    // Full-text with pagination
    Page<Product> findByNameContaining(String name, Pageable pageable);
    // ES: { "match": { "name": "laptop" } } + from/size pagination

    // Boolean + sort + pagination
    Page<Product> findByAvailableTrue(Pageable pageable);
}
```

---

## NativeQuery — Full-Text and Bool Queries

### Multi-Match Full-Text Search with Highlighting

```java
public SearchResponse<Product> search(String query, int page, int size) {
    Query esQuery = NativeQuery.builder()
        .withQuery(q -> q.multiMatch(mm -> mm
            .query(query)
            .fields("name", "description")   // search both fields
            .fuzziness("AUTO")               // fuzzy: auto-corrects typos
        ))
        .withHighlightQuery(new HighlightQuery(
            new Highlight(List.of(
                new HighlightField("name"),
                new HighlightField("description")
            )), Product.class))
        .withPageable(PageRequest.of(page, size))
        .build();

    SearchHits<Product> hits = elasticsearchOperations.search(esQuery, Product.class);

    // Each SearchHit contains: content (Product) + score + highlightFields
    return SearchResponse.of(
        hits.getSearchHits().stream().map(SearchHit::getContent).toList(),
        hits.getTotalHits(),
        page, size, Map.of()
    );
}
```

### Bool Query — must / should / filter

```java
public SearchResponse<Product> advancedSearch(String keyword, String category,
                                               Double minPrice, Double maxPrice,
                                               int page, int size) {
    Query esQuery = NativeQuery.builder()
        .withQuery(q -> q.bool(b -> {
            // MUST: hard requirement — must match
            if (category != null) {
                b.must(m -> m.term(t -> t.field("category").value(category)));
            }
            // SHOULD: boosts score, at least 1 required if present
            if (keyword != null) {
                b.should(s -> s.multiMatch(mm -> mm
                    .query(keyword).fields("name", "description")));
                b.minimumShouldMatch("1");
            }
            // FILTER: no score contribution, cached efficiently
            if (minPrice != null || maxPrice != null) {
                b.filter(f -> f.range(r -> {
                    r.field("price");
                    if (minPrice != null) r.gte(JsonData.of(minPrice));
                    if (maxPrice != null) r.lte(JsonData.of(maxPrice));
                    return r;
                }));
            }
            return b;
        }))
        .withPageable(PageRequest.of(page, size))
        .build();
}
```

### Bool Query Clause Types

| Clause | Behavior | Affects Score? |
|--------|----------|---------------|
| `must` | Document **must** match | ✅ Yes |
| `should` | Document **should** match; controlled by `minimumShouldMatch` | ✅ Yes |
| `filter` | Document **must** match, but score not calculated | ❌ No (cached) |
| `must_not` | Document **must NOT** match | ❌ No |

---

## Aggregations — Terms Bucket Count

```java
public Map<String, Long> aggregateByCategory() {
    Query esQuery = NativeQuery.builder()
        .withQuery(q -> q.matchAll(m -> m))     // match all documents
        .withAggregation("by_category",
            Aggregation.of(a -> a.terms(t ->
                t.field("category").size(50)    // keyword field required!
            )))
        .withMaxResults(0)                       // don't return hits, just aggregation
        .build();

    SearchHits<Product> hits = elasticsearchOperations.search(esQuery, Product.class);

    // Extract aggregation results
    Map<String, Long> result = new LinkedHashMap<>();
    AggregationsContainer<?> aggContainer = hits.getAggregations();
    if (aggContainer instanceof ElasticsearchAggregations esAggs) {
        ElasticsearchAggregation byCat = esAggs.get("by_category");
        byCat.aggregation().getAggregate().sterms()
            .buckets().array()
            .forEach(b -> result.put(b.key().stringValue(), b.docCount()));
    }
    return result;
    // → { "Electronics": 42, "Laptops": 18, "Accessories": 31 }
}
```

### Aggregation Types

| Aggregation | Purpose | Example |
|------------|---------|---------|
| `terms` | Group by field value, count per bucket | Categories with product counts |
| `range` | Group numeric values into ranges | Price ranges |
| `date_histogram` | Group dates by interval | Products per month |
| `avg` / `sum` / `min` / `max` | Metric aggregation | Average price per category |
| `cardinality` | Approximate unique count | Distinct categories |

---

## Highlighting — Matched Snippets

Highlighting returns the fields where query terms were found, with `<em>` tags wrapping matches:

```java
// Configure highlighting
.withHighlightQuery(new HighlightQuery(
    new Highlight(List.of(
        new HighlightField("name"),
        new HighlightField("description")
    )), Product.class))

// Access highlights in results
for (SearchHit<Product> hit : hits.getSearchHits()) {
    Map<String, List<String>> highlights = hit.getHighlightFields();
    List<String> nameHighlights = highlights.get("name");
    // → ["<em>Wireless</em> <em>Keyboard</em> RGB Backlit"]
}
```

---

## Bulk Indexing

```java
public void bulkIndex(List<ProductRequest> requests) {
    List<IndexQuery> queries = requests.stream()
        .map(req -> {
            Product p = toProduct(UUID.randomUUID().toString(), req);
            return new IndexQueryBuilder()
                .withId(p.getId())
                .withObject(p)
                .build();
        })
        .collect(Collectors.toList());

    // Single HTTP request to ES bulk API — much faster than N individual saves
    elasticsearchOperations.bulkIndex(queries, IndexCoordinates.of("products"));
}
```

**Performance benefit:** 1,000 individual saves = 1,000 HTTP roundtrips. Bulk indexing = 1 HTTP roundtrip.

---

## Index Management

```java
public void recreateIndex() {
    IndexOperations indexOps = elasticsearchOperations.indexOps(Product.class);
    if (indexOps.exists()) {
        indexOps.delete();                   // drop the index
    }
    indexOps.createWithMapping();            // create with @Document/@Field mappings
}
```

Spring Data Elasticsearch also supports auto-creation of the index on startup — controlled by `@Document(createIndex = true)` (default `true`).

---

## API Reference

| Method | URL | Description |
|--------|-----|-------------|
| `POST` | `/api/products` | Index a product document |
| `GET` | `/api/products` | Get all documents (use for small datasets) |
| `GET` | `/api/products/{id}` | Get document by ID |
| `PUT` | `/api/products/{id}` | Replace document |
| `DELETE` | `/api/products/{id}` | Delete document |
| `GET` | `/api/products/category/{cat}` | Term query by category |
| `GET` | `/api/products/price-range?min=&max=` | Range query |
| `GET` | `/api/products/tag/{tag}` | Tags contains |
| `GET` | `/api/products/available?page=&size=` | Available + paged + sorted by rating |
| `GET` | `/api/products/search?q=&page=&size=` | Multi-match full-text + highlighting |
| `GET` | `/api/products/search/advanced?keyword=&category=&minPrice=&maxPrice=` | Bool query |
| `GET` | `/api/products/aggregations/categories` | Terms aggregation per category |
| `POST` | `/api/products/bulk` | Bulk index list of products |
| `POST` | `/api/products/index/recreate` | Drop and recreate index |

### cURL Examples

```bash
# Index a product
curl -s -X POST http://localhost:8108/api/products \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Wireless Keyboard",
    "description": "Compact Bluetooth keyboard with backlit keys",
    "category": "Electronics",
    "price": 49.99,
    "stock": 250,
    "tags": ["bluetooth","keyboard","wireless"],
    "available": true,
    "createdDate": "2024-01-15",
    "rating": 4.5
  }' | jq .

# Full-text search with fuzzy matching (tolerates typos)
curl -s "http://localhost:8108/api/products/search?q=wirless+keyborad&page=0&size=5" | jq .

# Advanced bool query: Electronics under $100 matching "bluetooth"
curl -s "http://localhost:8108/api/products/search/advanced?keyword=bluetooth&category=Electronics&maxPrice=100" | jq .

# Aggregation: products per category
curl -s http://localhost:8108/api/products/aggregations/categories | jq .
# → {"Electronics": 42, "Accessories": 18}

# Range query: products $10–$50
curl -s "http://localhost:8108/api/products/price-range?min=10&max=50" | jq .

# Products with "bluetooth" tag
curl -s http://localhost:8108/api/products/tag/bluetooth | jq .

# Bulk index
curl -s -X POST http://localhost:8108/api/products/bulk \
  -H "Content-Type: application/json" \
  -d '[
    {"name":"Laptop","description":"Pro laptop","category":"Laptops","price":999.99,"stock":50,"tags":["laptop"],"available":true,"createdDate":"2024-01-01","rating":4.8},
    {"name":"Mouse","description":"Wireless mouse","category":"Electronics","price":29.99,"stock":500,"tags":["mouse","wireless"],"available":true,"createdDate":"2024-01-01","rating":4.2}
  ]' | jq .
```

---

## Running with Docker

```bash
# Start Elasticsearch with Docker
docker run -d \
  --name elasticsearch \
  -p 9200:9200 \
  -e "discovery.type=single-node" \
  -e "ELASTIC_PASSWORD=changeme" \
  -e "xpack.security.enabled=false" \
  docker.elastic.co/elasticsearch/elasticsearch:8.12.0

# Verify it's running
curl -s http://localhost:9200 | jq .name

# Start the Spring Boot app
cd 36-spring-data-elasticsearch
mvn spring-boot:run
```

---

## Key Learning Points

| # | Concept | Takeaway |
|---|---------|----------|
| 1 | **`@Document(indexName)`** | Maps a Java class to an Elasticsearch index; Spring Data creates the index on startup with proper field mappings |
| 2 | **`@Field(type = FieldType.Text)`** | Analyzed field — tokenized and stemmed — for full-text search with relevance scoring |
| 3 | **`@Field(type = FieldType.Keyword)`** | Not analyzed — for exact match, sorting, aggregations, and terms queries |
| 4 | **`@MultiField`** | Dual mapping: `name` as `text` (searchable) + `name.keyword` as `keyword` (sortable/aggregatable) |
| 5 | **`ElasticsearchRepository`** | Extends `CrudRepository`; derived query method names translate to ES queries automatically |
| 6 | **Derived query method naming** | `findByPriceBetween` → range query; `findByCategoryAndPrice` → bool must; `findByTagsContaining` → terms query |
| 7 | **`NativeQuery`** | Fluent builder for complex ES queries using the Java ES client API — full access to all query types |
| 8 | **Multi-match query** | Search across multiple fields simultaneously; `fuzziness("AUTO")` handles typos |
| 9 | **Bool query clauses** | `must` (required + scored), `should` (optional + scored), `filter` (required, not scored, cached) |
| 10 | **Aggregations** | `terms` aggregation groups documents by keyword field and counts per bucket — like `GROUP BY` in SQL |
| 11 | **`withMaxResults(0)`** | Return 0 hits but include aggregation results — efficient for analytics queries |
| 12 | **Highlighting** | `HighlightQuery` marks matching terms in results — used in search UIs to show why a document matched |
| 13 | **Bulk indexing** | `elasticsearchOperations.bulkIndex()` sends one HTTP request for N documents — essential for large datasets |
| 14 | **`IndexOperations`** | Programmatic index management: `exists()`, `delete()`, `createWithMapping()` — use in tests and migrations |
