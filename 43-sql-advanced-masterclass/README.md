# 43 — SQL Advanced Masterclass

## What Is This Project?

A comprehensive reference for **advanced SQL and database topics** critical for backend interviews — window functions, query execution plans, index internals, HikariCP tuning, Flyway migrations, optimistic vs pessimistic locking, and advanced JPA query techniques.

**Port:** `8115` | **Java:** 21 | **Spring Boot:** 3.2.3 | **DB:** H2 (PostgreSQL-compatible mode) + PostgreSQL via Testcontainers

---

## Topics to Cover

### 1. Window Functions
- `ROW_NUMBER() OVER (PARTITION BY dept ORDER BY salary DESC)` — unique row rank within partition
- `RANK()` — same rank for ties, gaps after ties
- `DENSE_RANK()` — same rank for ties, no gaps
- `NTILE(n)` — divide rows into n buckets
- `LAG(col, offset)` / `LEAD(col, offset)` — access previous/next row value
- `FIRST_VALUE()` / `LAST_VALUE()` — first/last value in the window frame
- `SUM() OVER (PARTITION BY ... ORDER BY ...)` — running totals
- `AVG() OVER (...)` — moving averages
- Frame clauses: `ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW`
- Spring Data JPA: `@Query` with native SQL for window functions

### 2. Query Execution Plans
- `EXPLAIN` vs `EXPLAIN ANALYZE` in PostgreSQL
- Reading a query plan: Seq Scan vs Index Scan vs Index Only Scan vs Bitmap Scan
- `cost=startup..total`, `rows`, `width` — what each means
- Join algorithms: Nested Loop, Hash Join, Merge Join — when each is chosen
- `enable_seqscan = off` for testing index usage
- Identifying slow queries with `pg_stat_statements`

### 3. Index Internals
- B-tree index structure — balanced tree, O(log n) lookups, range scans
- Hash index — O(1) equality lookups only, no range/sort
- Composite index column ordering — most selective or most queried column first
- Covering index (index-only scan) — include all projected columns in the index
- Partial index — `CREATE INDEX ON orders(status) WHERE status = 'PENDING'`
- Index on expression — `CREATE INDEX ON users(LOWER(email))`
- When indexes are NOT used — `LIKE '%value'`, functions on indexed column, low selectivity
- JPA: `@Index` on `@Table` annotation

### 4. HikariCP Connection Pool Tuning
- `maximumPoolSize` — the most important setting; formula: `(core_count * 2) + effective_spindle_count`
- `minimumIdle` — keep warm connections; set equal to `maximumPoolSize` for steady workloads
- `connectionTimeout` — max time to wait for a connection from pool (default 30s)
- `idleTimeout` — max time a connection sits idle before removal (default 10min)
- `maxLifetime` — max connection lifetime (default 30min); must be less than DB timeout
- `leakDetectionThreshold` — log if connection held longer than threshold
- `keepaliveTime` — periodic ping to prevent connections being killed by firewall/load balancer
- Monitoring: `hikaricp.connections.active`, `hikaricp.connections.idle`, `hikaricp.connections.pending`

### 5. Flyway Database Migrations
- Versioned migrations: `V1__create_schema.sql`, `V2__add_index.sql`
- Repeatable migrations: `R__seed_reference_data.sql` — runs when checksum changes
- `flyway_schema_history` table — tracks applied migrations
- Baseline: `spring.flyway.baseline-on-migrate=true` — for existing databases
- Out-of-order migrations: `spring.flyway.out-of-order=true`
- Undo migrations (Flyway Teams)
- Java-based migrations extending `BaseJavaMigration`
- Flyway with Testcontainers — always test migrations against real PostgreSQL
- Liquibase comparison: XML/YAML changesets, rollback support, `databaseChangeLog`

### 6. Database Locking
- Optimistic locking — `@Version` field; `ObjectOptimisticLockingFailureException` on conflict; retry loop pattern
- Pessimistic locking — `@Lock(LockModeType.PESSIMISTIC_WRITE)` → `SELECT ... FOR UPDATE`
- `PESSIMISTIC_READ` — shared lock; blocks writers, allows readers
- `PESSIMISTIC_WRITE` — exclusive lock; blocks both readers and writers
- Deadlock — circular dependency between locks; detection, prevention with consistent lock ordering
- `LockTimeoutException` — set with `@QueryHints(@QueryHint(name = HINT_SPEC_LOCK_TIMEOUT, value = "3000"))`

### 7. Advanced JPA Query Techniques
- `@NamedEntityGraph` + `@EntityGraph` — solve N+1 for specific queries
- `@QueryHints` — `HINT_FETCH_SIZE`, `HINT_READONLY`, `HINT_CACHE_MODE`
- Interface projections — SELECT only needed columns, auto-implemented by Spring Data
- Class-based projections (DTOs) — `new com.example.dto.ProductDto(p.id, p.name)` in JPQL
- `@Modifying(clearAutomatically = true)` — bulk UPDATE/DELETE + clear first-level cache
- `Specification<T>` API — type-safe dynamic query building
- `Criteria API` — programmatic queries, verbose but flexible
- `@NaturalId` — Hibernate-specific alternate key for lookup without surrogate key

### 8. Transactions at the Database Level
- ACID properties — Atomicity, Consistency, Isolation, Durability
- Isolation anomalies — dirty read, non-repeatable read, phantom read
- Isolation levels and which anomalies each prevents
- `SELECT FOR UPDATE SKIP LOCKED` — queue-style processing, used in outbox pattern
- Savepoints — partial rollback within a transaction

---

## Running the Project

```bash
cd 43-sql-advanced-masterclass
mvn spring-boot:run
# H2 console: http://localhost:8115/h2-console

# For PostgreSQL tests:
mvn test  # Testcontainers spins up PostgreSQL automatically
```
