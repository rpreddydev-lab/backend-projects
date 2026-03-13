# 39 — Spring Rate Limiting Masterclass

| | |
|---|---|
| **What** | Production-grade HTTP rate limiting for Spring Boot using two algorithms — **Token Bucket** (Caffeine in-memory) and **Sliding Window** (Redis + Lua script) — with a custom `@RateLimited` annotation and four key strategies (IP, API Key, Plan, Global) |
| **Why** | Rate limiting protects services from abuse, enforces fair usage across clients, and prevents resource exhaustion; this project demonstrates annotation-driven declarative rate limiting, algorithm trade-offs, plan-based monetisation tiers, and Micrometer metrics for observability |
| **Spring Boot** | 3.2.3 |
| **Java** | 21 |
| **Port** | 8111 |
| **Key Deps** | `spring-boot-starter-web`, `spring-boot-starter-data-redis`, `caffeine`, `micrometer-registry-prometheus` |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [@RateLimited Annotation](#ratelimited-annotation)
   - [Token Bucket Algorithm (Caffeine)](#token-bucket-algorithm-caffeine)
   - [Sliding Window Algorithm (Redis + Lua)](#sliding-window-algorithm-redis--lua)
   - [RateLimitInterceptor](#ratelimitinterceptor)
   - [RateLimitService — Facade & Metrics](#ratelimitservice--facade--metrics)
   - [Subscription Plans](#subscription-plans)
   - [RateLimitProperties — Configuration Binding](#ratelimitproperties--configuration-binding)
4. [Key Strategy Reference](#key-strategy-reference)
5. [Response Headers](#response-headers)
6. [API Reference](#api-reference)
7. [Configuration](#configuration)
8. [Running the Application](#running-the-application)
9. [cURL Examples](#curl-examples)
10. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
HTTP Request
     │
     ▼
┌──────────────────────────────────────┐
│         DispatcherServlet            │
└──────────────────┬───────────────────┘
                   │ HandlerInterceptor chain
                   ▼
┌──────────────────────────────────────┐
│       RateLimitInterceptor           │
│  1. Resolve @RateLimited annotation  │
│     (method → class fallback)        │
│  2. Determine key via KeyStrategy    │
│     IP / API_KEY / PLAN / GLOBAL     │
│  3. Call RateLimitService.check()    │
│  4. Set X-Rate-Limit-* headers       │
│  5. 429 if not allowed               │
└──────────────────┬───────────────────┘
                   │
         ┌─────────┴─────────┐
         │ RateLimitService  │ (records Micrometer counters)
         │ (facade / router) │
         └────┬──────────────┘
              │ routes to algorithm:
     ┌────────┴────────────────────────┐
     │                                 │
     ▼                                 ▼
┌──────────────────┐       ┌───────────────────────────┐
│ TokenBucket      │       │  SlidingWindowRedis        │
│ RateLimiter      │       │  RateLimiter               │
│                  │       │                            │
│ Caffeine Cache   │       │  Redis Sorted Set          │
│ synchronized     │       │  Lua script (atomic)       │
│ long[] state     │       │  ZREMRANGEBYSCORE + ZADD   │
│ {tokens, lastNs} │       │  Fallback → TokenBucket    │
└──────────────────┘       └───────────────────────────┘
         │                                 │
         └────────────────┬────────────────┘
                          ▼
                  RateLimitResult
                  {allowed, remaining,
                   limit, resetAfterSeconds}
                          │
                          ▼
              Response Headers Set:
              X-Rate-Limit-Limit
              X-Rate-Limit-Remaining
              X-Rate-Limit-Reset
              Retry-After (only on 429)
```

---

## Project Structure

```
39-spring-rate-limiting/
├── src/main/java/com/ratelimiting/
│   ├── RateLimitingApplication.java
│   ├── annotation/
│   │   └── RateLimited.java            # @interface with limit/windowSeconds/keyStrategy
│   ├── api/
│   │   ├── DemoController.java         # Demo endpoints for all 4 key strategies
│   │   └── RateLimitController.java    # Status/query endpoints
│   ├── config/
│   │   ├── RateLimitProperties.java    # @ConfigurationProperties("rate-limiting")
│   │   └── WebConfig.java              # Registers RateLimitInterceptor
│   ├── exception/
│   │   └── RateLimitExceededException.java  # Thrown on 429
│   ├── interceptor/
│   │   └── RateLimitInterceptor.java   # HandlerInterceptor — core entry point
│   ├── model/
│   │   ├── Plan.java                   # FREE/PRO/ENTERPRISE enum with quota
│   │   └── RateLimitResult.java        # allowed/remaining/limit/resetAfterSeconds
│   └── service/
│       ├── RateLimitService.java       # Facade: routes to limiter + Micrometer
│       ├── SlidingWindowRedisRateLimiter.java  # Redis Lua script algorithm
│       └── TokenBucketRateLimiter.java # Caffeine in-memory algorithm
└── src/main/resources/
    └── application.yml                 # Port 8111, Redis config, rate-limit tiers
```

---

## Core Concepts

### `@RateLimited` Annotation

A custom method/class-level annotation that declaratively applies rate limiting:

```java
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimited {
    long limit() default 20;              // max requests per window
    int  windowSeconds() default 60;     // window duration

    KeyStrategy keyStrategy() default KeyStrategy.IP;

    enum KeyStrategy {
        IP,       // throttle per client IP (X-Forwarded-For aware)
        API_KEY,  // throttle per X-Api-Key header value
        PLAN,     // throttle per X-User-Plan (FREE/PRO/ENTERPRISE)
        GLOBAL    // single shared counter for the entire endpoint URI
    }
}
```

Usage examples:

```java
// 5 req / 10 sec per IP
@RateLimited(limit = 5, windowSeconds = 10, keyStrategy = KeyStrategy.IP)

// Per API key (honours per-key overrides from config)
@RateLimited(limit = 10, windowSeconds = 60, keyStrategy = KeyStrategy.API_KEY)

// Plan-based — limit driven by Plan enum, not annotation
@RateLimited(keyStrategy = KeyStrategy.PLAN)

// Shared global counter across all callers for this URI
@RateLimited(limit = 3, windowSeconds = 5, keyStrategy = KeyStrategy.GLOBAL)
```

---

### Token Bucket Algorithm (Caffeine)

`TokenBucketRateLimiter` stores per-key state in a Caffeine in-memory cache. Each entry is a `long[2]` array: `{currentTokens, lastRefillNanos}`.

```
┌───────────────────────────────────────────┐
│  Token Bucket — key = "ip:192.168.1.5"    │
│                                           │
│  capacity = 5 tokens (== limit)           │
│  refillPerSecond = capacity / windowSecs  │
│                                           │
│  On each request (synchronized per key): │
│  ┌─────────────────────────────────────┐  │
│  │ elapsedNs = now - lastRefillNanos   │  │
│  │ refilled  = elapsedNs * rate / 1e9  │  │
│  │ tokens    = min(cap, tokens+refill) │  │
│  │ if tokens >= 1 → allow, tokens--   │  │
│  │ else → deny                         │  │
│  └─────────────────────────────────────┘  │
└───────────────────────────────────────────┘
```

```java
// Core refill formula
long refilled = (long)(elapsedNs * refillPerSecond / 1_000_000_000.0);
tokens = Math.min(capacity, tokens + refilled);
state[0] = tokens;            // write back
state[1] = nowNanos;          // update refill timestamp

if (tokens >= 1) {
    state[0]--;               // consume one token
    return new RateLimitResult(true, state[0], capacity, resetSecs);
} else {
    return new RateLimitResult(false, 0, capacity, resetSecs);
}
```

**Key properties:**
- `Caffeine.newBuilder().expireAfterAccess(1, HOURS)` — automatic eviction of idle keys
- `synchronized` block scoped per cache entry (`state` array) — thread-safe without global lock
- `refillPerSecond = (double) capacity / windowSeconds` — continuous fractional refill

---

### Sliding Window Algorithm (Redis + Lua)

`SlidingWindowRedisRateLimiter` uses a **Redis Sorted Set** where each request is stored as a member with its Unix timestamp (milliseconds) as the score. An atomic Lua script handles the entire check-and-record in one Redis round-trip.

```
Redis Key: "apikey:key-pro"
Sorted Set (score = request timestamp ms):

  score: 1700000000000  member: "1700000000000-0"
  score: 1700000001000  member: "1700000001000-0"
  score: 1700000050000  member: "1700000050000-0"
  ...

  Window = [now - windowMs, now]

  ZREMRANGEBYSCORE key '-inf' windowStart   → evict old entries
  count = ZCARD key                         → count in window
  if count < limit:
      ZADD key now "now-nanoTime"           → record request
      EXPIRE key ttlSeconds                 → sliding TTL
      return {count+1, 1 (allowed)}
  else:
      return {count, 0 (denied)}
```

```lua
-- Lua script executed atomically in Redis
local key         = KEYS[1]
local now         = tonumber(ARGV[1])
local windowMs    = tonumber(ARGV[2])
local limit       = tonumber(ARGV[3])
local member      = ARGV[4]
local ttlSeconds  = tonumber(ARGV[5])

redis.call('ZREMRANGEBYSCORE', key, '-inf', now - windowMs)
local count = redis.call('ZCARD', key)

if count < limit then
    redis.call('ZADD', key, now, member)
    redis.call('EXPIRE', key, ttlSeconds)
    return {count + 1, 1}
else
    return {count, 0}
end
```

```java
// Fallback to TokenBucket when Redis is unavailable
@ConditionalOnBean(StringRedisTemplate.class)
@Service
public class SlidingWindowRedisRateLimiter {
    public RateLimitResult tryConsume(String key, long limit, int windowSeconds) {
        try {
            // Execute Lua script
            List<Long> result = redisTemplate.execute(script,
                List.of(key),
                String.valueOf(now), String.valueOf(windowMs),
                String.valueOf(limit), member, String.valueOf(windowSeconds + 1));
            boolean allowed = result.get(1) == 1L;
            long count      = result.get(0);
            return new RateLimitResult(allowed, allowed ? limit - count : 0,
                                       limit, windowSeconds);
        } catch (Exception e) {
            // Degrade gracefully: fall back to in-memory token bucket
            log.warn("Redis unavailable, falling back to TokenBucket: {}", e.getMessage());
            return tokenBucketFallback.tryConsume(key, limit, windowSeconds);
        }
    }
}
```

---

### `RateLimitInterceptor`

The `HandlerInterceptor` that ties everything together. Runs in `preHandle()` — before the controller method executes.

```java
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    public static final String HEADER_LIMIT     = "X-Rate-Limit-Limit";
    public static final String HEADER_REMAINING = "X-Rate-Limit-Remaining";
    public static final String HEADER_RESET     = "X-Rate-Limit-Reset";
    public static final String HEADER_RETRY     = "Retry-After";

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {
        if (!(handler instanceof HandlerMethod hm)) return true;

        // Method-level annotation wins; fall back to class-level
        RateLimited annotation = hm.getMethodAnnotation(RateLimited.class);
        if (annotation == null) {
            annotation = hm.getBeanType().getAnnotation(RateLimited.class);
        }
        if (annotation == null) return true;   // no annotation → pass through

        RateLimitResult result = evaluate(annotation, request);
        addHeaders(response, result);           // always set headers

        if (!result.isAllowed()) {
            throw new RateLimitExceededException(result);  // → HTTP 429
        }
        return true;
    }
}
```

**Key strategy resolution inside `evaluate()`:**

| Strategy | Cache Key | Limit Source |
|---|---|---|
| `IP` | `"ip:" + resolveIp(request)` | annotation `limit` |
| `API_KEY` | `"apikey:" + X-Api-Key header` | `min(annotation.limit, configuredKeyLimit)` |
| `PLAN` | `"plan:PLAN_NAME:userId"` | `Plan.getRequestsPerWindow()` |
| `GLOBAL` | `"global:" + request.getRequestURI()` | annotation `limit` |

**IP resolution** is `X-Forwarded-For`-aware — takes the first IP in the chain (leftmost = original client).

---

### `RateLimitService` — Facade & Metrics

`RateLimitService` is the facade that selects the correct algorithm and records Micrometer counters:

```java
@Service
public class RateLimitService {

    // Redis limiter is optional — null when Redis is not available
    private final SlidingWindowRedisRateLimiter redisLimiter;    // @Autowired(required=false)
    private final TokenBucketRateLimiter        tokenBucketLimiter;
    private final Counter allowedCounter;   // "rate_limit_allowed_total"
    private final Counter throttledCounter; // "rate_limit_throttled_total"

    // API-Key path: prefers Redis sliding window if available
    public RateLimitResult checkByApiKey(String apiKey) {
        int limit = properties.getApiKeyLimits().getOrDefault(apiKey, properties.getDefaultLimit());
        String key = "apikey:" + apiKey;
        RateLimitResult result = (redisLimiter != null)
            ? redisLimiter.tryConsume(key, limit, properties.getWindowSeconds())
            : tokenBucketLimiter.tryConsume(key, limit, properties.getWindowSeconds());
        record(result);
        return result;
    }

    // Generic path (used by interceptor): always token bucket
    public RateLimitResult check(String key, long limit, int windowSeconds) {
        RateLimitResult result = tokenBucketLimiter.tryConsume(key, limit, windowSeconds);
        record(result);
        return result;
    }

    // Plan path: limit determined by Plan enum
    public RateLimitResult checkByPlan(String userId, Plan plan) {
        String key = "plan:" + plan.name() + ":" + userId;
        return tokenBucketLimiter.tryConsume(key, plan.getRequestsPerWindow(), plan.getWindowSeconds());
    }

    private void record(RateLimitResult result) {
        if (result.isAllowed()) allowedCounter.increment();
        else throttledCounter.increment();
    }
}
```

---

### Subscription Plans

`Plan` enum encodes request quotas for each subscription tier:

```java
public enum Plan {
    FREE(10, 60),          // 10 req / 60 sec
    PRO(100, 60),          // 100 req / 60 sec
    ENTERPRISE(1000, 60);  // 1000 req / 60 sec

    private final int requestsPerWindow;
    private final int windowSeconds;
}
```

Activated via the `X-User-Plan` HTTP header. The interceptor calls `Plan.valueOf(planHeader.toUpperCase())` and defaults to `FREE` on missing/invalid values. The cache key format is `"plan:PRO:user-42"` — isolation per user per plan.

---

### `RateLimitProperties` — Configuration Binding

```java
@Component
@ConfigurationProperties(prefix = "rate-limiting")
public class RateLimitProperties {
    private int defaultLimit = 20;       // fallback for unknown API keys
    private int windowSeconds = 60;      // default window
    private Map<String, Integer> apiKeyLimits = new HashMap<>();  // per-key overrides
}
```

Bound from `application.yml`:

```yaml
rate-limiting:
  default-limit: 20
  window-seconds: 60
  api-key-limits:
    key-free: 10
    key-pro: 100
    key-enterprise: 1000
```

---

## Key Strategy Reference

| Strategy | Header Used | Cache Key Format | Algorithm |
|---|---|---|---|
| `IP` | `X-Forwarded-For` / `remoteAddr` | `ip:<ip-address>` | Token Bucket |
| `API_KEY` | `X-Api-Key` | `apikey:<key-value>` | Sliding Window (Redis) or Token Bucket |
| `PLAN` | `X-User-Plan`, `X-User-Id` | `plan:<PLAN>:<userId>` | Token Bucket |
| `GLOBAL` | — (endpoint URI) | `global:<requestURI>` | Token Bucket |

---

## Response Headers

Every rate-limited response (allowed or denied) includes:

| Header | Value | Description |
|---|---|---|
| `X-Rate-Limit-Limit` | `20` | Maximum requests in the window |
| `X-Rate-Limit-Remaining` | `17` | Tokens/requests remaining |
| `X-Rate-Limit-Reset` | `45` | Seconds until the window resets |
| `Retry-After` | `45` | Only on HTTP 429 — seconds until retry is safe |

---

## API Reference

### Demo Endpoints (`DemoController`)

| Method | Path | Rate Limit | Strategy |
|---|---|---|---|
| `GET` | `/api/ip-limited` | 5 req / 10 sec | IP |
| `GET` | `/api/api-key-limited` | 10 req / 60 sec (or config override) | API_KEY |
| `GET` | `/api/plan-limited` | 10/100/1000 per 60 sec | PLAN |
| `GET` | `/api/global-limited` | 3 req / 5 sec shared | GLOBAL |
| `GET` | `/api/public` | None | — |

### Status Endpoints (`RateLimitController`)

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/rate-limit/status/ip` | Remaining quota for caller's IP |
| `GET` | `/api/rate-limit/status/api-key?key=<key>` | Remaining quota for an API key |
| `GET` | `/api/rate-limit/status/plan?userId=<id>&plan=<PLAN>` | Remaining quota for user+plan |

---

## Configuration

```yaml
# application.yml
server:
  port: 8111

spring:
  data:
    redis:
      host: localhost
      port: 6379

rate-limiting:
  default-limit: 20          # unknown API keys get this limit
  window-seconds: 60         # default window in seconds
  api-key-limits:
    key-free: 10             # 10 req/60s
    key-pro: 100             # 100 req/60s
    key-enterprise: 1000     # 1000 req/60s
```

---

## Running the Application

### Option 1 — In-Memory Only (no Redis required)

```bash
cd 39-spring-rate-limiting
mvn spring-boot:run
# SlidingWindowRedisRateLimiter won't be created; falls back to TokenBucket for all strategies
```

### Option 2 — With Redis (sliding window enabled for API key strategy)

```bash
# Start Redis
docker run -d -p 6379:6379 redis:7-alpine

cd 39-spring-rate-limiting
mvn spring-boot:run
```

### Option 3 — Docker Compose

```bash
cd 39-spring-rate-limiting
docker-compose up -d
```

---

## cURL Examples

### IP-Based Rate Limiting (5 req / 10 sec)

```bash
# First 5 requests allowed
for i in {1..5}; do
  echo "Request $i:"
  curl -s -I http://localhost:8111/api/ip-limited \
    | grep -E "X-Rate-Limit|HTTP/"
  echo "---"
done

# 6th request → 429
curl -v http://localhost:8111/api/ip-limited 2>&1 | grep -E "< HTTP|Retry-After|X-Rate"
```

### API Key Strategy (per-key config)

```bash
# Free tier key (10 req / 60 sec)
curl -H "X-Api-Key: key-free" http://localhost:8111/api/api-key-limited
# Response: X-Rate-Limit-Limit: 10

# Pro tier key (100 req / 60 sec)
curl -H "X-Api-Key: key-pro" http://localhost:8111/api/api-key-limited
# Response: X-Rate-Limit-Limit: 100

# Unknown key (default: 20 req / 60 sec)
curl -H "X-Api-Key: unknown-key" http://localhost:8111/api/api-key-limited
# Response: X-Rate-Limit-Limit: 20
```

### Plan-Based Rate Limiting

```bash
# FREE plan (10 req / 60 sec)
curl -H "X-User-Plan: FREE" -H "X-User-Id: user-1" \
  http://localhost:8111/api/plan-limited

# PRO plan (100 req / 60 sec)
curl -H "X-User-Plan: PRO" -H "X-User-Id: user-1" \
  http://localhost:8111/api/plan-limited

# ENTERPRISE plan (1000 req / 60 sec)
curl -H "X-User-Plan: ENTERPRISE" -H "X-User-Id: user-2" \
  http://localhost:8111/api/plan-limited
```

### Global Rate Limiting (3 req / 5 sec shared)

```bash
# All callers share one counter — 4th request from ANY caller → 429
for i in {1..4}; do
  curl -s -o /dev/null -w "Request $i: HTTP %{http_code}\n" \
    http://localhost:8111/api/global-limited
done
```

### Rate Limit Status Query

```bash
# Check IP status
curl http://localhost:8111/api/rate-limit/status/ip
# {"allowed":true,"limit":20,"remaining":19,"resetAfterSeconds":60,"keyType":"ip","key":"127.0.0.1"}

# Check API key status
curl "http://localhost:8111/api/rate-limit/status/api-key?key=key-pro"
# {"allowed":true,"limit":100,"remaining":99,...}

# Check plan status
curl "http://localhost:8111/api/rate-limit/status/plan?userId=user-1&plan=PRO"
# {"allowed":true,"limit":100,"remaining":99,...}
```

### Prometheus Metrics

```bash
curl http://localhost:8111/actuator/prometheus \
  | grep rate_limit
# rate_limit_allowed_total{...} 47.0
# rate_limit_throttled_total{...} 3.0
```

### Simulate 429

```bash
# Hit global endpoint 4 times (limit = 3 / 5 sec)
for i in {1..4}; do
  STATUS=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8111/api/global-limited)
  echo "Request $i: $STATUS"
done
# Request 1: 200
# Request 2: 200
# Request 3: 200
# Request 4: 429
```

---

## Key Learning Points

| Concept | Detail |
|---|---|
| **Token Bucket** | Continuous fractional refill using `elapsedNs * rate / 1e9`; Caffeine cache stores `long[]{tokens, lastRefillNanos}` per key; `synchronized` on the array prevents race conditions |
| **Sliding Window** | Redis Sorted Set with timestamp scores; Lua script executes `ZREMRANGEBYSCORE + ZCARD + ZADD + EXPIRE` atomically — no race window |
| **Lua atomicity** | Redis executes Lua scripts single-threaded and atomically — no need for WATCH/MULTI/EXEC transactions; ideal for rate counters |
| **Algorithm comparison** | Token Bucket: smooth bursty traffic, good for local/no-Redis; Sliding Window: precise request-count fairness, best for distributed systems |
| **Graceful degradation** | `@Autowired(required=false)` for `SlidingWindowRedisRateLimiter`; on Redis failure, Lua exceptions fall back to TokenBucket silently |
| **`@RateLimited` annotation** | Declarative, composable, applies at method or class level; `KeyStrategy` enum cleanly separates the four throttling dimensions |
| **Annotation resolution order** | `hm.getMethodAnnotation()` first, then `hm.getBeanType().getAnnotation()` — method wins over class |
| **`X-Forwarded-For` awareness** | Split on `,`, take `[0].trim()` — correctly handles proxy chains where LB appends IP addresses |
| **Plan-based monetisation** | `Plan` enum self-contains `requestsPerWindow` + `windowSeconds`; changing tier limits is a code change (could be externalised to DB for SaaS) |
| **Per-key limit overrides** | `Map<String,Integer> apiKeyLimits` in config; `getOrDefault(apiKey, defaultLimit)` — zero extra code for new keys |
| **Response headers** | `X-Rate-Limit-Limit`, `X-Rate-Limit-Remaining`, `X-Rate-Limit-Reset` — standard convention; `Retry-After` only on 429 |
| **Micrometer counters** | `rate_limit_allowed_total` + `rate_limit_throttled_total` registered at construction time — always present in Prometheus even at zero |
| **`HandlerInterceptor` vs Filter** | `HandlerInterceptor.preHandle()` runs after Spring MVC routing — knows the target method, can read method annotations; Servlet Filter runs earlier but has no method context |
| **Thread safety** | Token bucket: `synchronized(state)` per cache entry, not a global lock — high concurrency with low contention; Redis Lua: server-side atomicity |
| **Global rate limiting** | `"global:" + requestURI` key means all callers share one bucket — useful for protecting expensive endpoints regardless of who calls |
