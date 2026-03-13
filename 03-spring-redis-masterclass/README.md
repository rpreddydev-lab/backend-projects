# 03 — Spring Boot Redis Masterclass

## What Is This Project?

A comprehensive Spring Boot application demonstrating **every major Redis feature and data structure** through practical, production-grade implementations. It covers Redis as an in-memory data store, cache, message broker, rate limiter, session store, distributed lock provider, and reactive data source.

Every service class has detailed Javadoc explaining the Redis commands used, their time complexity, and the reasoning behind each design decision.

## Why Does It Exist?

Redis is used in almost every production Spring Boot application — usually just as a simple key-value cache. This project teaches all the other things Redis can do and explains *why* each feature is the right tool for each job:

| What Redis replaces | Redis feature shown here |
|---|---|
| SQL-backed shopping cart (N writes per item) | Hash — one `HSET` per field, no full rewrite |
| Polling for leaderboard data | Sorted Set — O(log N) rank lookups always sorted |
| INCR in Java (race condition) | Counter — `INCR` is atomic, no locks needed |
| Approximating unique visitors with SQL `COUNT DISTINCT` | HyperLogLog — constant memory, 0.81% error |
| Presence tracking with DB queries | Sets — `SADD`/`SMEMBERS` for online users |
| Kafka just for cross-process messaging | Pub/Sub — fire-and-forget event broadcasting |
| Kafka just for durable ordered events | Streams — persistent log with consumer groups |
| DB-backed rate limiting (slow, blocking) | Lua script on Sorted Set — atomic, sub-millisecond |
| `synchronized` block (single JVM only) | Redisson distributed lock — works across all pods |
| Stateful HTTP sessions (sticky routing) | Spring Session — sessions in Redis, any pod serves any user |

## How Is It Implemented?

Each concept lives in its own service class. The controllers are thin adapters that expose HTTP endpoints for each service. The configuration (`RedisConfig`) explains the Lettuce vs Jedis choice, serialization strategies, and connection pooling.

```
HTTP Request
     │
     ▼
Controller (CartController, LeaderboardController, ...)
     │
     ▼
Service (CartService, LeaderboardService, RateLimiterService, ...)
     │                                    │
     ▼                                    ▼
RedisTemplate<String, Object>    ReactiveRedisTemplate (for reactive flows)
     │
     ▼
Lettuce (NIO connection pool) → Redis :6379
```

---

## Table of Contents
1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Redis Concepts Covered](#redis-concepts-covered)
   - [1. String / Counter](#1-string--counter)
   - [2. Hash — Shopping Cart](#2-hash--shopping-cart)
   - [3. Sorted Set — Leaderboard](#3-sorted-set--leaderboard)
   - [4. Set — Online Users](#4-set--online-users)
   - [5. HyperLogLog — Unique Visitors](#5-hyperloglog--unique-visitors)
   - [6. Geo — Location Search](#6-geo--location-search)
   - [7. Pub/Sub — Event Broadcasting](#7-pubsub--event-broadcasting)
   - [8. Streams — Durable Order Queue](#8-streams--durable-order-queue)
   - [9. Rate Limiting — Sliding Window Lua](#9-rate-limiting--sliding-window-lua)
   - [10. Distributed Lock — Redisson](#10-distributed-lock--redisson)
   - [11. Spring Cache Abstraction](#11-spring-cache-abstraction)
   - [12. Spring Session](#12-spring-session)
   - [13. Pipeline — Batch Commands](#13-pipeline--batch-commands)
   - [14. Transactions — MULTI/EXEC](#14-transactions--multiexec)
   - [15. Reactive Redis](#15-reactive-redis)
   - [16. Serialization Strategies](#16-serialization-strategies)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Running the Tests](#running-the-tests)
7. [Configuration](#configuration)
8. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `spring-boot-starter-data-redis` | Spring Data Redis, Lettuce driver |
| `spring-data-redis` reactive | `ReactiveRedisTemplate` |
| `redisson-spring-boot-starter` | Distributed lock, advanced Redis client |
| `spring-session-data-redis` | HTTP sessions stored in Redis |
| `spring-boot-starter-cache` | `@Cacheable/@CacheEvict/@CachePut` abstraction |
| `spring-boot-starter-web` | REST API |
| `spring-boot-starter-actuator` | Health indicator, metrics |
| `testcontainers` (Redis) | Integration tests with real Redis |

| Property | Value |
|---|---|
| **Port** | `8080` |
| **Java** | 21 |
| **Spring Boot** | 3.2.3 |
| **Redis** | `localhost:6379`, password: `redispass` |
| **Package** | `com.redis.masterclass` |

---

## Project Structure

```
src/main/java/com/redis/masterclass/
│
├── config/
│   ├── RedisConfig.java              # ★ Lettuce setup, 3 template types, serialization
│   ├── CacheConfig.java              # Spring Cache → Redis manager, TTLs per cache
│   └── PubSubConfig.java             # MessageListenerAdapter, RedisMessageListenerContainer
│
├── controller/
│   ├── CartController.java           # /api/cart — Hash operations
│   ├── LeaderboardController.java    # /api/leaderboard — Sorted Set operations
│   ├── GeoController.java            # /api/geo — Geo commands
│   ├── LockController.java           # /api/lock — Distributed lock demo
│   ├── RateLimitController.java      # /api/rate-limit — Rate limiter demo
│   ├── StreamController.java         # /api/stream — Publish to stream
│   ├── ProductController.java        # /api/products — Cached CRUD
│   └── DemoController.java           # /api/demo — misc operations
│
├── service/
│   ├── CartService.java              # Hash: HSET/HGET/HGETALL/HDEL
│   ├── LeaderboardService.java       # ZSet: ZADD/ZRANK/ZREVRANGE/ZINCRBY
│   ├── CounterService.java           # String: INCR/INCRBY/DECRBY/GET
│   ├── OnlineUsersService.java       # Set: SADD/SREM/SMEMBERS/SCARD/SINTER
│   ├── HyperLogLogService.java       # PFADD/PFCOUNT (unique visitor estimation)
│   ├── GeoService.java               # GEOADD/GEODIST/GEORADIUS/GEOSEARCH
│   ├── TokenService.java             # String: SET EX NX (token with TTL)
│   ├── TransactionService.java       # MULTI/EXEC/DISCARD (transactions)
│   └── ReactiveRedisService.java     # ReactiveRedisTemplate flows
│
├── ratelimit/
│   └── RateLimiterService.java       # ★ Lua script sliding window rate limiter
│
├── lock/
│   └── DistributedLockService.java   # Redisson RLock — cross-pod distributed lock
│
├── pipeline/
│   └── PipelineService.java          # executePipelined() — batch many commands in 1 RTT
│
├── pubsub/
│   ├── EventPublisher.java           # PUBLISH channel message
│   └── EventSubscriber.java          # MessageListener — SUBSCRIBE
│
├── stream/
│   ├── OrderStreamProducer.java      # XADD — append to stream
│   └── OrderStreamConsumer.java      # XREADGROUP — consumer group processing
│
├── cache/
│   └── ProductCacheService.java      # @Cacheable/@CacheEvict/@CachePut
│
├── session/
│   ├── SessionConfig.java            # @EnableRedisHttpSession
│   ├── SessionService.java           # Programmatic session management
│   └── SessionEventListener.java     # SessionCreatedEvent, SessionDestroyedEvent
│
├── serialization/
│   ├── CompressedJsonRedisSerializer.java   # GZIP + JSON for large values
│   ├── PrefixedStringRedisSerializer.java   # Adds namespace prefix to all keys
│   └── SerializerBenchmark.java             # Compares serializer size/speed
│
├── health/
│   └── RedisHealthIndicator.java     # Custom /actuator/health contributor
│
├── metrics/
│   └── RedisMetricsService.java      # Micrometer counters/timers for Redis ops
│
├── scheduler/
│   └── CacheWarmupScheduler.java     # @Scheduled — pre-loads cache on startup
│
└── repository/
    ├── ProductRepository.java         # JPA — H2 source of truth
    ├── ProductRedisRepositoryService.java  # Redis object storage (CRUD via RedisTemplate)
    └── entity/
        └── ProductRedisEntity.java    # @RedisHash entity (Spring Data Redis Repositories)
```

---

## Redis Concepts Covered

### 1. String / Counter

**File:** `service/CounterService.java`

The simplest Redis data structure. A String can hold any byte sequence up to 512 MB. Used here as an atomic counter:

```java
// INCR — atomic increment (no race condition, no locks)
Long newCount = redisTemplate.opsForValue().increment(key);

// INCRBY — add N atomically
redisTemplate.opsForValue().increment(key, 5L);

// SET with TTL and NX (set-if-not-exists) — for locks, tokens
Boolean set = redisTemplate.opsForValue().setIfAbsent("token:abc123", userId,
        Duration.ofHours(1));   // NX EX 3600
```

**Why not use Java `AtomicLong`?** — It only works within a single JVM. Multiple pods would maintain separate counters. Redis `INCR` is server-side atomic and spans all pods.

---

### 2. Hash — Shopping Cart

**File:** `service/CartService.java`

A Redis Hash stores a map of field → value under one key. Perfect for shopping carts where each product is a field:

```
Key:     masterclass:cart:user42
Fields:  prod-101 → {"productId":"prod-101","name":"Laptop","qty":2,"price":999.99}
         prod-205 → {"productId":"prod-205","name":"Mouse","qty":1,"price":29.99}
```

```java
// Add/update one item — only touches that one field
redisTemplate.opsForHash().put(cartKey, item.getProductId(), item);
redisTemplate.expire(cartKey, Duration.ofSeconds(ttl));

// Load entire cart — 1 RTT
Map<Object, Object> cart = redisTemplate.opsForHash().entries(cartKey);

// Remove one item — HDEL
redisTemplate.opsForHash().delete(cartKey, productId);

// Count items — HLEN
Long count = redisTemplate.opsForHash().size(cartKey);
```

**Why Hash over JSON string?** — If you stored the entire cart as one JSON string, removing item requires: GET → deserialize → remove → serialize → SET. Five operations vs one `HDEL`.

---

### 3. Sorted Set — Leaderboard

**File:** `service/LeaderboardService.java`

A Sorted Set stores `(member, score)` pairs, always sorted by score. O(log N) for rank lookups:

```java
// ZADD — add/update player score
redisTemplate.opsForZSet().add(leaderboardKey, playerId, score);

// ZINCRBY — atomically add points
redisTemplate.opsForZSet().incrementScore(leaderboardKey, playerId, pointsEarned);

// ZREVRANK — rank in descending order (rank 0 = highest score)
Long rank = redisTemplate.opsForZSet().reverseRank(leaderboardKey, playerId);

// ZREVRANGE — top N players with scores
Set<ZSetOperations.TypedTuple<Object>> top10 = redisTemplate.opsForZSet()
        .reverseRangeWithScores(leaderboardKey, 0, 9);
```

---

### 4. Set — Online Users

**File:** `service/OnlineUsersService.java`

A Redis Set stores unique strings with O(1) add/remove/contains:

```java
// Mark user online — SADD
redisTemplate.opsForSet().add("masterclass:online:users", userId);
redisTemplate.expire("masterclass:online:users", Duration.ofMinutes(5));

// Check if online — SISMEMBER
Boolean online = redisTemplate.opsForSet().isMember("masterclass:online:users", userId);

// Get all online users — SMEMBERS
Set<Object> all = redisTemplate.opsForSet().members("masterclass:online:users");

// Users online in BOTH rooms (set intersection) — SINTER
Set<Object> inBothRooms = redisTemplate.opsForSet().intersect(roomAKey, roomBKey);
```

---

### 5. HyperLogLog — Unique Visitors

**File:** `service/HyperLogLogService.java`

HyperLogLog provides approximate unique counts using constant memory (~12 KB regardless of how many elements you add). The maximum error rate is 0.81%.

```java
// Track a page view — PFADD
redisTemplate.opsForHyperLogLog().add("masterclass:visits:" + date, userId);

// Get approximate unique visitor count — PFCOUNT
Long unique = redisTemplate.opsForHyperLogLog().size("masterclass:visits:" + date);

// Merge multiple HLLs — PFMERGE (e.g., weekly from daily)
redisTemplate.opsForHyperLogLog().union("masterclass:visits:week", dailyKeys);
```

**Why not `COUNT DISTINCT`?** — SQL `COUNT DISTINCT` must scan every row. HyperLogLog uses fixed 12 KB memory regardless of how many unique visitors you track.

---

### 6. Geo — Location Search

**File:** `service/GeoService.java`

Redis can store geographic coordinates and query by radius or bounding box:

```java
// Add a location — GEOADD
redisTemplate.opsForGeo().add("masterclass:stores", point, storeId);

// Find stores within 5 km — GEOSEARCH
GeoResults<RedisGeoCommands.GeoLocation<Object>> near = redisTemplate.opsForGeo()
    .search("masterclass:stores",
        new Circle(new Point(lon, lat), new Distance(5, RedisGeoCommands.DistanceUnit.KILOMETERS)));

// Distance between two stores
Distance dist = redisTemplate.opsForGeo()
    .distance("masterclass:stores", storeA, storeB, RedisGeoCommands.DistanceUnit.KILOMETERS);
```

---

### 7. Pub/Sub — Event Broadcasting

**Files:** `pubsub/EventPublisher.java`, `pubsub/EventSubscriber.java`, `config/PubSubConfig.java`

Redis Pub/Sub is fire-and-forget message broadcasting. Subscribers must be online — messages are not persisted:

```java
// Publisher — PUBLISH
redisTemplate.convertAndSend("masterclass:events", eventJson);

// Subscriber registered as MessageListener bean
@Bean
MessageListenerAdapter listenerAdapter(EventSubscriber subscriber) {
    return new MessageListenerAdapter(subscriber, "onMessage");
}

@Bean
RedisMessageListenerContainer container(RedisConnectionFactory factory,
                                        MessageListenerAdapter listener) {
    var container = new RedisMessageListenerContainer();
    container.setConnectionFactory(factory);
    container.addMessageListener(listener,
        new PatternTopic("masterclass:events"));   // supports glob patterns
    return container;
}
```

**Pub/Sub vs Streams:** Pub/Sub has no persistence — if no subscriber is listening, the message is lost. Use Streams (below) when you need at-least-once delivery.

---

### 8. Streams — Durable Order Queue

**Files:** `stream/OrderStreamProducer.java`, `stream/OrderStreamConsumer.java`

Redis Streams are an append-only persistent log with consumer group semantics (similar to Kafka):

```java
// Producer — XADD masterclass:orders MAXLEN ~ 10000 * field1 val1 ...
var record = StreamRecords.newRecord().in(streamKey).ofMap(fields);
RecordId id = redisTemplate.opsForStream().add(record);
// Returns: "1704067200000-0" (milliseconds-sequence)

// Consumer group setup (once at startup):
// XGROUP CREATE masterclass:orders order-processors $ MKSTREAM
redisTemplate.opsForStream().createGroup(streamKey, "order-processors");

// Consumer — XREADGROUP GROUP order-processors consumer-1 COUNT 10 BLOCK 2000 STREAMS key >
List<MapRecord<String,Object,Object>> messages =
    redisTemplate.opsForStream().read(Consumer.from("order-processors", "consumer-1"),
        StreamReadOptions.empty().count(10).block(Duration.ofSeconds(2)),
        StreamOffset.create(streamKey, ReadOffset.lastConsumed()));

// Acknowledge — XACK (removes from PEL - Pending Entry List)
redisTemplate.opsForStream().acknowledge(streamKey, "order-processors", record.getId());
```

**Stream anatomy:**
- `XADD` — append a new entry (auto-ID: `<ms>-<seq>`)
- `XREAD` — simple read without groups (each consumer sees all messages)
- `XREADGROUP` — consumer group: each message goes to exactly one consumer
- `XACK` — acknowledge; removes from the Pending Entry List
- `XPENDING` — list unacknowledged messages (for monitoring / recovery)
- `XAUTOCLAIM` — steal stale messages from a dead consumer

---

### 9. Rate Limiting — Sliding Window Lua

**File:** `ratelimit/RateLimiterService.java`

A Lua script executes atomically on Redis, preventing race conditions between check-and-increment:

```lua
-- KEYS[1] = sorted-set key
-- ARGV[1] = current timestamp (ms), ARGV[2] = window (ms), ARGV[3] = limit, ARGV[4] = TTL
local key = KEYS[1]
local now = tonumber(ARGV[1])
local window = tonumber(ARGV[2])
local limit = tonumber(ARGV[3])

redis.call('ZREMRANGEBYSCORE', key, '-inf', now - window)  -- remove old entries
redis.call('ZADD', key, now, now .. '-' .. math.random())  -- add this request
local count = redis.call('ZCARD', key)                     -- count in window
redis.call('EXPIRE', key, tonumber(ARGV[4]))
return count   -- caller rejects if count > limit
```

```java
// Java side:
Long count = redisTemplate.execute(slidingWindowScript,
    List.of(rateLimitKey),
    String.valueOf(now), String.valueOf(windowMs), String.valueOf(limit), String.valueOf(ttl));

if (count > requestsPerWindow) {
    throw new RateLimitExceededException("Rate limit exceeded: " + count + "/" + requestsPerWindow);
}
```

**Why Lua?** — Without Lua, the ZADD and ZCARD are separate commands. A burst of concurrent requests could all pass the count check before any of them add their entry. The Lua script is guaranteed atomic.

---

### 10. Distributed Lock — Redisson

**File:** `lock/DistributedLockService.java`

When multiple pods process the same resource concurrently, a Java `synchronized` block only works within one JVM. Redisson's `RLock` uses Redis to coordinate across all pods:

```java
RLock lock = redissonClient.getLock("masterclass:lock:" + resourceId);

boolean acquired = lock.tryLock(5, 30, TimeUnit.SECONDS);
// 5 sec wait, 30 sec lease (auto-released if pod crashes)
if (!acquired) {
    throw new ResourceBusyException("Resource " + resourceId + " is locked");
}
try {
    // critical section — only one pod here at a time
    processOrder(resourceId);
} finally {
    lock.unlock();
}
```

**Redisson vs SET NX PX:** Redisson handles automatic lock expiry renewal (Watchdog thread extends the lease while the lock holder is still alive), handles edge cases, and provides `RReadWriteLock`, `RSemaphore`, `RCountDownLatch`.

---

### 11. Spring Cache Abstraction

**File:** `cache/ProductCacheService.java`, `config/CacheConfig.java`

Spring's `@Cacheable` annotation adds Redis caching to any service method without changing the method body:

```java
@Service
public class ProductCacheService {

    @Cacheable(value = "products", key = "#id",
               unless = "#result == null")    // don't cache null
    public Product findById(Long id) {
        return productRepository.findById(id).orElse(null);  // DB only called on cache miss
    }

    @CachePut(value = "products", key = "#product.id")  // always writes to cache
    public Product save(Product product) { return productRepository.save(product); }

    @CacheEvict(value = "products", key = "#id")        // removes from cache
    public void delete(Long id) { productRepository.deleteById(id); }

    @CacheEvict(value = "products", allEntries = true)  // clears whole cache
    @Scheduled(fixedRate = 600_000)
    public void evictAll() {}
}
```

Cache TTLs are configured per cache name in `CacheConfig.java`:
```java
RedisCacheConfiguration.defaultCacheConfig()
    .entryTtl(Duration.ofMinutes(30))
    .serializeValuesWith(RedisSerializationContext.SerializationPair
        .fromSerializer(new GenericJackson2JsonRedisSerializer(objectMapper)));
```

---

### 12. Spring Session

**File:** `session/SessionConfig.java`

HTTP sessions stored in Redis. Zero code changes required — just add the annotation:

```java
@Configuration
@EnableRedisHttpSession(maxInactiveIntervalInSeconds = 1800)
public class SessionConfig {}
```

**Benefit:** Any pod in a load-balanced cluster can serve any user's request — no sticky sessions needed. Session is in Redis, visible to all pods.

---

### 13. Pipeline — Batch Commands

**File:** `pipeline/PipelineService.java`

Normally each Redis command costs one network round-trip. Pipelining sends many commands in one shot:

```java
List<Object> results = redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
    for (String key : keys) {
        connection.stringCommands().get(key.getBytes());
    }
    return null;
});
// All commands sent in 1 RTT → results list has one entry per command
```

**Use when:** Pre-loading batch data, warming caches, bulk reads/writes.

---

### 14. Transactions — MULTI/EXEC

**File:** `service/TransactionService.java`

Redis transactions queue commands and execute them atomically (no other client can interleave):

```java
redisTemplate.execute(new SessionCallback<>() {
    @Override
    public Object execute(RedisOperations operations) {
        operations.multi();  // MULTI — start transaction
        try {
            operations.opsForValue().set("balance:user1", newBalance1);
            operations.opsForValue().set("balance:user2", newBalance2);
            return operations.exec();  // EXEC — execute all queued commands
        } catch (Exception e) {
            operations.discard();  // DISCARD — cancel
            throw e;
        }
    }
});
```

**Important:** Redis transactions do NOT support rollback on logic errors — `EXEC` runs all queued commands regardless. Use `WATCH` (optimistic locking) for conditional execution.

---

### 15. Reactive Redis

**File:** `service/ReactiveRedisService.java`

`ReactiveRedisTemplate` returns `Mono<T>` and `Flux<T>` for non-blocking I/O in WebFlux applications:

```java
// Non-blocking set with TTL
Mono<Boolean> result = reactiveRedisTemplate.opsForValue()
    .set(key, value, Duration.ofMinutes(10));

// Non-blocking stream-based processing
Flux<String> allKeys = reactiveRedisTemplate.keys("masterclass:*");

// Reactive pub/sub subscription
Flux<ReactiveSubscription.Message<String, String>> messages =
    reactiveRedisTemplate.listenTo(ChannelTopic.of("events"));
```

---

### 16. Serialization Strategies

**Files:** `config/RedisConfig.java`, `serialization/`

| Serializer | Keys stored as | Values stored as | Use when |
|---|---|---|---|
| `StringRedisSerializer` | UTF-8 string | UTF-8 string | Keys always; simple string values |
| `Jackson2JsonRedisSerializer<T>` | — | JSON (no @class) | Single-type caches, human-readable |
| `GenericJackson2JsonRedisSerializer` | — | JSON with `@class` field | Mixed-type values, polymorphism |
| `JdkSerializationRedisSerializer` | — | Java binary | **Avoid** — opaque, large, JVM-version tied |
| `CompressedJsonRedisSerializer` | — | GZIP JSON | Large values where memory matters |

---

## REST API Reference

### Cart — `/api/cart`
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/cart/{userId}/items` | Add item to cart |
| `GET` | `/api/cart/{userId}` | Get entire cart |
| `GET` | `/api/cart/{userId}/items/{productId}` | Get one item |
| `DELETE` | `/api/cart/{userId}/items/{productId}` | Remove item |
| `DELETE` | `/api/cart/{userId}` | Clear cart |

### Leaderboard — `/api/leaderboard`
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/leaderboard/score` | Submit score |
| `GET` | `/api/leaderboard/top/{n}` | Top N players |
| `GET` | `/api/leaderboard/rank/{playerId}` | Player rank |
| `POST` | `/api/leaderboard/increment` | Add points atomically |

### Rate Limit — `/api/rate-limit`
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/rate-limit/check/{clientId}` | Check remaining quota |
| `POST` | `/api/rate-limit/request/{clientId}` | Attempt rate-limited request |

### Stream — `/api/stream`
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/stream/orders` | Publish order to stream |
| `GET` | `/api/stream/orders/pending` | View pending messages |

### Lock — `/api/lock`
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/lock/{resourceId}` | Acquire lock and do work |

### Geo — `/api/geo`
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/geo/stores` | Add store location |
| `GET` | `/api/geo/stores/nearby` | Find stores within radius |
| `GET` | `/api/geo/stores/distance` | Distance between two stores |

---

## Running the Application

### Prerequisites
- Java 21+, Maven 3.6+
- **Redis** running on `localhost:6379` with password `redispass`

```bash
# Start Redis with Docker
docker run -d --name redis \
  -p 6379:6379 \
  redis:7-alpine \
  redis-server --requirepass redispass

# Start the application
cd 03-spring-redis-masterclass
mvn spring-boot:run
```

---

## Running the Tests

Tests use **Testcontainers** — a real Redis container is started automatically:

```bash
mvn test
```

Test classes:
- `BaseIntegrationTest.java` — shared Testcontainers setup
- `RedisIntegrationTest.java` — all data structure operations
- `RateLimiterIntegrationTest.java` — concurrent rate limit correctness
- `LeaderboardServiceTest.java` — sorted set operations
- `ProductCacheServiceTest.java` — cache hit/miss verification

---

## Configuration

Key `application.properties` settings:

```properties
spring.data.redis.host=localhost
spring.data.redis.port=6379
spring.data.redis.password=redispass
spring.data.redis.database=0

# Lettuce connection pool
spring.data.redis.lettuce.pool.max-active=10
spring.data.redis.lettuce.pool.max-idle=5
spring.data.redis.lettuce.pool.min-idle=2

# Session
spring.session.store-type=redis
spring.session.redis.flush-mode=on-save

# App-level key prefixes
app.redis.keys.cart=masterclass:cart:
app.redis.keys.leaderboard=masterclass:leaderboard
app.redis.keys.stream=masterclass:orders

# Cart TTL (seconds)
app.redis.ttl.cart=3600

# Rate limiter
app.ratelimit.requests-per-minute=10
app.ratelimit.window-seconds=60
```

---

## Key Learning Points

| Concept | File to read |
|---|---|
| Lettuce vs Jedis, serialization choice | `config/RedisConfig.java` |
| Hash for shopping cart (`HSET/HGETALL`) | `service/CartService.java` |
| ZSet for leaderboard (`ZADD/ZREVRANK`) | `service/LeaderboardService.java` |
| `INCR` atomic counter | `service/CounterService.java` |
| HyperLogLog unique counts | `service/HyperLogLogService.java` |
| Geo radius search | `service/GeoService.java` |
| Pub/Sub fire-and-forget | `pubsub/EventPublisher.java`, `EventSubscriber.java` |
| Redis Streams consumer group | `stream/OrderStreamProducer.java`, `OrderStreamConsumer.java` |
| Sliding window Lua rate limiter | `ratelimit/RateLimiterService.java` |
| Redisson distributed lock | `lock/DistributedLockService.java` |
| Spring Cache `@Cacheable` | `cache/ProductCacheService.java` |
| Spring Session in Redis | `session/SessionConfig.java` |
| Pipelining — batch commands | `pipeline/PipelineService.java` |
| MULTI/EXEC transactions | `service/TransactionService.java` |
| Reactive `ReactiveRedisTemplate` | `service/ReactiveRedisService.java` |
