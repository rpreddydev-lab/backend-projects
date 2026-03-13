# 25 — Spring Caching Masterclass

## What Is This Project?

A **comprehensive Spring Boot caching reference** covering all five cache
annotations (`@Cacheable`, `@CachePut`, `@CacheEvict`, `@CacheConfig`, `@Caching`),
Caffeine in-process cache with per-cache TTL and size configuration, SpEL key
expressions, conditional caching, custom `KeyGenerator`, and Micrometer cache
metrics.

**Port:** 8097

---

## Why Does It Exist?

| Problem | Solution |
|---|---|
| "The product lookup is slow — it hits the DB on every request" | `@Cacheable("products")` — load from DB once, serve from Caffeine in-memory cache subsequently |
| "After updating a product, users still see the old cached data" | `@CachePut("products")` — write-through: always executes, always updates the cache with the new value |
| "Deleting a product leaves stale data in the cache" | `@CacheEvict(allEntries=true)` — invalidate all entries in the cache on delete |
| "Prices change every minute — I don't want them cached for 5 minutes" | Per-cache TTL in `CacheConfig`: `prices` cache has 1-minute TTL vs `products` 5-minute TTL |
| "Out-of-stock products should never be cached" | `@Cacheable(unless = "#result.stock == 0")` — conditional exclusion via SpEL |
| "How do I observe cache hit rate in production?" | `Caffeine.newBuilder().recordStats()` + Micrometer — `cache.gets`, `cache.puts`, `cache.evictions` at `/actuator/prometheus` |

---

## How Is It Implemented?

```
HTTP GET /api/products/{id}
│
▼
ProductService.getProductById(id)
│
├─ @Cacheable("products", key="#id")
│   ┌── Cache HIT? ──▶ return cached Product (no DB call)
│   └── Cache MISS? ─▶ DB query ──▶ store in cache ──▶ return Product
│
HTTP PUT /api/products/{id}
│
▼
ProductService.updateProduct(id, product)
│
└─ @CachePut("products", key="#id")
    │
    ▼ always executes
    DB update ──▶ update cache with fresh value ──▶ return updated Product

HTTP DELETE /api/products/{id}
│
▼
ProductService.deleteProduct(id)
│
└─ @CacheEvict("products", allEntries=true)
    │
    ▼
    DB delete ──▶ invalidate entire products cache
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [@Cacheable — Cache-Aside Read Pattern](#1-cacheable--cache-aside-read-pattern)
   - [@CachePut — Write-Through Pattern](#2-cacheput--write-through-pattern)
   - [@CacheEvict — Cache Invalidation](#3-cacheevict--cache-invalidation)
   - [@Caching — Compose Multiple Operations](#4-caching--compose-multiple-operations)
   - [Conditional Caching — condition and unless](#5-conditional-caching--condition-and-unless)
   - [SpEL Key Expressions](#6-spel-key-expressions)
   - [Per-Cache Configuration — Caffeine](#7-per-cache-configuration--caffeine)
   - [Custom KeyGenerator](#8-custom-keygenerator)
   - [Micrometer Cache Metrics](#9-micrometer-cache-metrics)
   - [Self-Invocation Problem](#10-self-invocation-problem)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Configuration Reference](#configuration-reference)
7. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `spring-boot-starter-cache` | `@EnableCaching`, `@Cacheable`, `@CachePut`, `@CacheEvict` |
| `caffeine` | High-performance in-process cache; `maximumSize`, `expireAfterWrite`, `recordStats()` |
| `spring-boot-starter-data-redis` | Optional Redis CacheManager (L2 distributed cache) |
| Micrometer + Prometheus | Cache hit/miss/eviction metrics |
| H2 | In-memory database for demos |

---

## Project Structure

```
25-spring-caching-masterclass/
└── src/main/java/com/caching/
    ├── config/
    │   └── CacheConfig.java            # @EnableCaching, per-cache Caffeine specs, KeyGenerator
    ├── controller/
    │   ├── ProductController.java      # CRUD endpoints + search
    │   ├── CategoryController.java     # Category CRUD
    │   └── CacheManagementController.java  # /cache/evict, /cache/stats
    ├── service/
    │   ├── ProductService.java         # @Cacheable, @CachePut, @CacheEvict, @Caching
    │   ├── CategoryService.java        # categories cache
    │   └── PriceService.java           # Short-TTL (1 min) prices cache
    ├── model/
    │   ├── Product.java
    │   └── Category.java
    └── repository/
        ├── ProductRepository.java
        └── CategoryRepository.java
```

---

## Core Concepts

### 1. @Cacheable — Cache-Aside Read Pattern

```java
// Cache miss: load from DB and store in cache
// Cache hit: return from Caffeine without hitting DB
@Cacheable(cacheNames = "products", key = "#id", unless = "#result.stock == 0")
public Product getProductById(Long id) {
    log.info("[DB HIT] Loading product {} from database", id);  // only logs on cache miss
    return productRepository.findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
}

// Fixed key for list — cache entire list under "all"
@Cacheable(cacheNames = "products", key = "'all'", unless = "#result.isEmpty()")
public List<Product> getAllProducts() {
    log.info("[DB HIT] Loading all products from database");
    return productRepository.findAll();
}

// Search results in a separate cache with different TTL
@Cacheable(cacheNames = "product-search", key = "#name.toLowerCase()")
public List<Product> searchProductsByName(String name) {
    log.info("[DB HIT] Searching products by name: '{}'", name);
    return productRepository.findByNameContainingIgnoreCase(name);
}
```

**How it works:**
1. Spring intercepts the call via AOP proxy
2. Constructs the cache key from the `key` SpEL expression
3. Checks the Caffeine cache — if hit, returns the cached value (method not invoked)
4. On miss, invokes the method, evaluates `unless`, and stores the result

---

### 2. @CachePut — Write-Through Pattern

`@CachePut` **always executes** the method AND updates the cache. Use after save/update
to keep cache in sync:

```java
// Always executes. Always stores result in cache.
// After save, any @Cacheable("products", key="#id") will get the fresh value.
@CachePut(cacheNames = "products", key = "#result.id")
public Product saveProduct(Product product) {
    log.info("[DB WRITE] Saving product: {}", product.getName());
    return productRepository.save(product);
}

@CachePut(cacheNames = "products", key = "#id")
public Product updateProduct(Long id, Product updated) {
    Product existing = productRepository.findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    existing.setName(updated.getName());
    existing.setPrice(updated.getPrice());
    return productRepository.save(existing);
    // key="#id" — key is the method parameter, result is stored in cache
}
```

**Key difference from `@Cacheable`:**
- `@Cacheable` — skip method if cache hit
- `@CachePut` — always invoke method, always update cache

---

### 3. @CacheEvict — Cache Invalidation

```java
// Evict only the specific product entry
@CacheEvict(cacheNames = "products", key = "#id")
public void deleteProduct(Long id) {
    productRepository.deleteById(id);
}

// Evict ALL entries in the products cache (e.g. bulk import)
@CacheEvict(cacheNames = "products", allEntries = true)
public void clearAllProducts() {
    log.info("Clearing entire products cache");
}

// Evict multiple caches on delete
@Caching(evict = {
    @CacheEvict(cacheNames = "products", key = "#id"),
    @CacheEvict(cacheNames = "product-search", allEntries = true),
    @CacheEvict(cacheNames = "category-products", allEntries = true)
})
public void deleteProductAndClearRelated(Long id) {
    productRepository.deleteById(id);
}

// beforeInvocation: evict BEFORE the method runs (default = false = evict after)
// Use true when the method itself may throw — don't want stale data if it fails
@CacheEvict(cacheNames = "prices", key = "#productId", beforeInvocation = true)
public void evictPrice(Long productId) {
    log.info("Price cache evicted for product {}", productId);
}
```

---

### 4. @Caching — Compose Multiple Operations

Combine multiple cache operations on a single method:

```java
// Update product AND evict related caches in one atomic operation
@Caching(
    put = {
        @CachePut(cacheNames = "products", key = "#result.id")
    },
    evict = {
        @CacheEvict(cacheNames = "product-search", allEntries = true),
        @CacheEvict(cacheNames = "category-products", key = "#result.category.name.toLowerCase()")
    }
)
public Product updateProductAndEvictRelated(Product product) {
    return productRepository.save(product);
}
```

---

### 5. Conditional Caching — `condition` and `unless`

| Attribute | When evaluated | Use for |
|---|---|---|
| `condition` | Before method invocation | "cache only if parameter meets condition" |
| `unless` | After method invocation (result available) | "don't cache this result" |

```java
// condition: only cache if id > 0 (parameter check)
@Cacheable(cacheNames = "products", key = "#id", condition = "#id > 0")
public Product getProductById(Long id) { ... }

// unless: don't cache products with 0 stock (result check)
@Cacheable(cacheNames = "products", key = "#id", unless = "#result.stock == 0")
public Product getProductWithStockCheck(Long id) { ... }

// unless: don't cache empty lists
@Cacheable(cacheNames = "products", key = "'all'", unless = "#result.isEmpty()")
public List<Product> getAllProducts() { ... }

// condition + unless combined
@Cacheable(cacheNames = "prices",
           key = "#productId",
           condition = "#productId != null",
           unless = "#result == null")
public BigDecimal getLivePrice(Long productId) { ... }
```

---

### 6. SpEL Key Expressions

Spring Cache keys are Spring Expression Language (SpEL) expressions:

```java
// Method parameter
key = "#id"                                // Long parameter named 'id'
key = "#product.id"                        // field access on parameter

// String literal (note single quotes inside double quotes)
key = "'all'"                              // fixed string key "all"

// Concatenation
key = "#productId + '-' + #customerId"     // "123-user456"

// Method call on parameter
key = "#name.toLowerCase()"               // normalize case

// Result reference (only in @CachePut / @Cacheable with unless)
key = "#result.id"                         // use returned object's id as key

// Root object (class/method info)
key = "#root.methodName + #id"             // "getProductById123"
```

---

### 7. Per-Cache Configuration — Caffeine

Each cache has its own max size and TTL configured programmatically:

```java
@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    @Primary
    public CacheManager cacheManager() {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
            buildCache("products",          500, Duration.ofMinutes(5)),
            buildCache("categories",        100, Duration.ofMinutes(10)),
            buildCache("prices",            500, Duration.ofMinutes(1)),   // short TTL — volatile
            buildCache("product-search",    200, Duration.ofMinutes(2)),
            buildCache("category-products", 100, Duration.ofMinutes(5))
        ));
        return manager;
    }

    private CaffeineCache buildCache(String name, int maxSize, Duration ttl) {
        return new CaffeineCache(name,
            Caffeine.newBuilder()
                .maximumSize(maxSize)          // LRU eviction when full
                .expireAfterWrite(ttl)         // TTL from time of write
                .recordStats()                 // enables Micrometer metrics!
                .build()
        );
    }
}
```

**`expireAfterWrite` vs `expireAfterAccess`:**
- `expireAfterWrite(ttl)` — expires TTL after last **write** — good for data with known staleness window
- `expireAfterAccess(ttl)` — expires TTL after last **read or write** — good for session-like data

---

### 8. Custom KeyGenerator

When `key` SpEL is not expressive enough, use a custom `KeyGenerator`:

```java
@Bean("compositeKeyGenerator")
public KeyGenerator compositeKeyGenerator() {
    return (Object target, Method method, Object... params) -> {
        StringJoiner key = new StringJoiner(",", "[", "]");
        Arrays.stream(params).map(Object::toString).forEach(key::add);
        return target.getClass().getSimpleName() + "." + method.getName() + key;
        // e.g. "ProductService.searchProductsByName[widget]"
    };
}

// Usage — omit key= when using keyGenerator=
@Cacheable(cacheNames = "product-search", keyGenerator = "compositeKeyGenerator")
public List<Product> searchProducts(String name, String category) { ... }
```

---

### 9. Micrometer Cache Metrics

```java
Caffeine.newBuilder()
    .recordStats()  // <-- enables stats collection
    .build()
```

With `recordStats()`, Caffeine exposes stats via Micrometer:

| Metric | Description |
|---|---|
| `cache.gets{result="hit"}` | Cache hits per second |
| `cache.gets{result="miss"}` | Cache misses per second |
| `cache.puts` | Entries added to cache |
| `cache.evictions` | LRU evictions (when cache is full) |
| `cache.size` | Current number of cached entries |

**View in Actuator:**
```bash
curl http://localhost:8097/actuator/caches
curl http://localhost:8097/actuator/metrics/cache.gets?tag=name:products&tag=result:hit
```

**Hit rate formula:**
$$\text{Hit Rate} = \frac{\text{cache.gets[hit]}}{\text{cache.gets[hit]} + \text{cache.gets[miss]}}$$

---

### 10. Self-Invocation Problem

Spring Cache uses AOP proxies. Calling a cached method from **within the same class**
bypasses the proxy and **skips the cache**:

```java
// ❌ WRONG — self-invocation bypasses the cache proxy
public void process(Long id) {
    Product product = getProductById(id);  // cache NOT hit — direct call
}

// ✅ CORRECT — inject self via ApplicationContext
@Service
public class ProductService implements ApplicationContextAware {
    private ApplicationContext applicationContext;

    private ProductService self() {
        return applicationContext.getBean(ProductService.class);  // get the proxy
    }

    public void process(Long id) {
        Product product = self().getProductById(id);  // cache IS hit
    }
}
```

Alternatively, restructure to avoid self-calls (better design).

---

## REST API Reference

**Base URL:** `http://localhost:8097`

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/products` | Get all products (cached under key 'all') |
| `GET` | `/api/products/{id}` | Get product by ID (cached by id) |
| `GET` | `/api/products/search?name=widget` | Search (cached in product-search) |
| `GET` | `/api/products/category/{name}` | Products by category (cached) |
| `POST` | `/api/products` | Create product (@CachePut) |
| `PUT` | `/api/products/{id}` | Update product (@CachePut) |
| `DELETE` | `/api/products/{id}` | Delete product (@CacheEvict) |
| `GET` | `/api/prices/{productId}` | Live price (1-min cache) |
| `GET` | `/api/prices/{productId}/discounted?customerId=x` | Discounted price |
| `DELETE` | `/cache/evict/products` | Manually evict entire products cache |
| `GET` | `/actuator/caches` | List all caches and their managers |
| `GET` | `/actuator/metrics/cache.gets` | Cache hit/miss metrics |

### Example — Observe Cache Behaviour

```bash
# First call — cache miss (check logs for "[DB HIT]")
curl http://localhost:8097/api/products/1

# Second call — cache hit (no "[DB HIT]" log)
curl http://localhost:8097/api/products/1

# Update product — @CachePut updates cache
curl -X PUT http://localhost:8097/api/products/1 \
  -H "Content-Type: application/json" \
  -d '{"name":"Updated Widget","price":29.99}'

# Next read — serves fresh value from cache (updated by @CachePut)
curl http://localhost:8097/api/products/1

# Check cache stats
curl "http://localhost:8097/actuator/metrics/cache.gets?tag=name:products"
```

---

## Running the Application

```bash
cd 25-spring-caching-masterclass
./mvnw spring-boot:run
```

- **Port:** 8097
- **H2 Console:** http://localhost:8097/h2-console

---

## Configuration Reference

```yaml
spring:
  cache:
    type: caffeine   # switch to 'redis' for distributed cache

# Caffeine defaults (overridden per-cache in CacheConfig.java)
caffeine:
  default-spec: maximumSize=1000,expireAfterWrite=600s
```

**Per-cache TTL (in `CacheConfig.java`):**

| Cache | Max Size | TTL | Reason |
|---|---|---|---|
| `products` | 500 | 5 min | General product data |
| `categories` | 100 | 10 min | Rarely changes |
| `prices` | 500 | 1 min | Volatile — price fluctuations |
| `product-search` | 200 | 2 min | Search results |
| `category-products` | 100 | 5 min | Products by category |

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| `@Cacheable` vs `@CachePut` | `ProductService.java` | `@Cacheable` skips method on hit; `@CachePut` always executes but updates cache — use for save/update |
| `unless` vs `condition` | `ProductService.java` | `condition` evaluated before method (can't see result); `unless` evaluated after (can use `#result`) |
| Per-cache TTL | `CacheConfig.java` | `SimpleCacheManager` with `CaffeineCache` allows different TTL per cache; not possible with simple `spring.cache.caffeine.spec` |
| `allEntries=true` | `ProductService.java` | Use when result doesn't tell you what keys are stale — e.g. delete operation invalidates all search results |
| `beforeInvocation=true` | `PriceService.java` | Evict before method runs — guarantees eviction even if method throws an exception |
| `recordStats()` | `CacheConfig.java` | Must be explicitly enabled per cache; exposes hit rate, miss rate, eviction count to Micrometer |
| Self-invocation bypass | `ProductService.java` | Spring AOP proxy is bypassed for same-class calls — inject `self()` via `ApplicationContext.getBean()` or restructure |
| Key normalization | `ProductService.java` | `key = "#name.toLowerCase()"` — normalize case so "Widget" and "widget" resolve to same cache key |
| `expireAfterWrite` | `CacheConfig.java` | TTL from time of write — correct for data with known staleness window; `expireAfterAccess` for session-like data |
| SpEL `#result` | `ProductService.java` | Only available in `unless` (post-method) and `@CachePut key` — not available in `condition` |
