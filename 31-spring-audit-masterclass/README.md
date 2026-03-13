# 31 — Spring Audit Masterclass

## What & Why

| Question | Answer |
|----------|--------|
| **What is this project?** | A comprehensive guide to entity auditing in Spring Boot — combining Spring Data JPA auditing (`@CreatedDate`, `@CreatedBy`) with Hibernate Envers for full revision history, custom revision metadata, and time-travel queries. |
| **Why does it matter?** | Audit trails are a compliance and debugging requirement in most enterprise systems. Knowing who changed what, when, and from where is essential for financial, medical, and legal applications. |
| **Core framework** | Spring Data JPA + Hibernate Envers + Spring Security (for `@CreatedBy`) |
| **Port** | `8103` |
| **Database** | H2 in-memory (`auditdb`) |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Spring Data JPA Auditing](#spring-data-jpa-auditing)
4. [Hibernate Envers: @Audited](#hibernate-envers-audited)
5. [Custom Revision Entity](#custom-revision-entity)
6. [Custom Revision Listener](#custom-revision-listener)
7. [Soft Delete](#soft-delete)
8. [@NotAudited — Excluding Fields](#notaudited--excluding-fields)
9. [AuditService — Querying History](#auditservice--querying-history)
10. [Time-Travel Queries](#time-travel-queries)
11. [API Reference](#api-reference)
12. [Running the Project](#running-the-project)
13. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
HTTP Request (with Spring Security BasicAuth)
         │
         ▼
┌─────────────────────────────────────────────────────────┐
│              EmployeeController / DepartmentController   │
└──────────────────────┬──────────────────────────────────┘
                       │
          ┌────────────▼────────────┐
          │     EmployeeService     │
          └────────────┬────────────┘
                       │  save / update / delete
          ┌────────────▼────────────────────────────┐
          │           JPA (Hibernate)                │
          │                                          │
          │  ┌──────────────────────────────────┐   │
          │  │  Spring Data JPA Auditing         │   │
          │  │  @CreatedDate → employees.created_at │ │
          │  │  @CreatedBy  → employees.created_by  │ │
          │  └──────────────────────────────────┘   │
          │                                          │
          │  ┌──────────────────────────────────┐   │
          │  │  Hibernate Envers                 │   │
          │  │  INSERT/UPDATE/DELETE             │   │
          │  │       → revinfo (revision metadata│   │
          │  │       → employees_aud (entity     │   │
          │  │         snapshot per revision)    │   │
          │  └──────────────────────────────────┘   │
          └─────────────────────────────────────────┘
                       │
          ┌────────────▼───────────────┐
          │       H2 Database          │
          │                            │
          │  employees (current state) │
          │  employees_aud (history)   │
          │  revinfo (revision meta)   │
          └────────────────────────────┘
```

---

## Project Structure

```
src/main/java/com/audit/
├── domain/
│   ├── Employee.java                   # @Audited entity with soft delete
│   ├── Department.java                 # @Audited entity
│   ├── CustomRevisionEntity.java       # Extended revision with username, IP
│   └── CustomRevisionEntityListener.java  # Populates username, clientIp
├── config/
│   ├── JpaAuditingConfig.java          # @EnableJpaAuditing, AuditorAware
│   └── SecurityConfig.java             # Basic auth config
├── audit/
│   ├── AuditService.java               # AuditReader queries
│   └── RevisionInfo.java               # Wrapper for entity + revision + type
├── service/
│   ├── EmployeeService.java
│   └── DepartmentService.java
├── repository/
│   ├── EmployeeRepository.java
│   └── DepartmentRepository.java
└── api/
    ├── EmployeeController.java
    ├── DepartmentController.java
    └── AuditController.java
```

---

## Spring Data JPA Auditing

Spring Data JPA automatically manages four audit fields via `AuditingEntityListener`.

### Configuration

```java
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorProvider")
public class JpaAuditingConfig {

    /**
     * AuditorAware — supplies the "current user" for @CreatedBy / @LastModifiedBy.
     * Reads from Spring Security's SecurityContextHolder.
     */
    @Bean
    public AuditorAware<String> auditorProvider() {
        return () -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth == null || !auth.isAuthenticated()) {
                return Optional.of("system");
            }
            return Optional.of(auth.getName());
        };
    }
}
```

### Entity with Audit Fields

```java
@Entity
@EntityListeners(AuditingEntityListener.class)   // required!
public class Employee {

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;          // set once on INSERT

    @LastModifiedDate
    @Column(nullable = false)
    private Instant updatedAt;          // updated on every UPDATE

    @CreatedBy
    @Column(nullable = false, updatable = false)
    private String createdBy;           // username from AuditorAware

    @LastModifiedBy
    @Column(nullable = false)
    private String lastModifiedBy;      // last user to update
}
```

### What Gets Tracked

| Field | Annotation | Updated on | Source |
|-------|-----------|-----------|--------|
| `createdAt` | `@CreatedDate` | INSERT only | System clock |
| `updatedAt` | `@LastModifiedDate` | INSERT + every UPDATE | System clock |
| `createdBy` | `@CreatedBy` | INSERT only | `AuditorAware` |
| `lastModifiedBy` | `@LastModifiedBy` | INSERT + every UPDATE | `AuditorAware` |

---

## Hibernate Envers: @Audited

Hibernate Envers creates **audit tables** (named `{entity}_aud`) that store a snapshot of the entity after every INSERT, UPDATE, and DELETE.

### Enabling Envers

```xml
<dependency>
    <groupId>org.hibernate.orm</groupId>
    <artifactId>hibernate-envers</artifactId>
</dependency>
```

No additional Spring configuration required — Envers auto-configures with Spring Boot.

### @Audited Entity

```java
@Entity
@Table(name = "employees")
@EntityListeners(AuditingEntityListener.class)
@Audited    // ← enables revision tracking for ALL fields
public class Employee {
    @Id
    private Long id;

    private String firstName;
    private String lastName;
    private String email;
    private String department;
    private Double salary;

    @NotAudited          // ← exclude this field from revision tracking
    private String password;

    @ElementCollection
    @Audited             // ← track changes to the skills collection too
    private List<String> skills;
}
```

### Generated Audit Tables

Envers creates these tables automatically:

```sql
-- Revision metadata (one row per change event)
CREATE TABLE revinfo (
    rev     INTEGER PRIMARY KEY,
    revtstmp BIGINT,          -- epoch millis of change
    username VARCHAR(255),    -- from CustomRevisionEntity
    client_ip VARCHAR(255),
    change_reason VARCHAR(255)
);

-- Entity snapshots (one row per entity change)
CREATE TABLE employees_aud (
    id         BIGINT,
    rev        INTEGER REFERENCES revinfo(rev),
    revtype    SMALLINT,      -- 0=ADD, 1=MOD, 2=DEL
    first_name VARCHAR(255),
    last_name  VARCHAR(255),
    email      VARCHAR(255),
    department VARCHAR(255),
    salary     DOUBLE,
    deleted    BOOLEAN
    -- password NOT included (@NotAudited)
);
```

### Revision Types

| `revtype` | Constant | Meaning |
|-----------|----------|---------|
| `0` | `RevisionType.ADD` | Entity created |
| `1` | `RevisionType.MOD` | Entity updated |
| `2` | `RevisionType.DEL` | Entity deleted |

---

## Custom Revision Entity

By default, Envers only stores revision number and timestamp. Extending `CustomRevisionEntity` adds username, IP address, and change reason.

```java
@Entity
@Table(name = "revinfo")
@RevisionEntity(CustomRevisionEntityListener.class)
public class CustomRevisionEntity {

    @Id
    @GeneratedValue
    @RevisionNumber       // marks this as the revision number field
    private int id;

    @RevisionTimestamp    // marks this as the timestamp field
    private long timestamp;

    @Column(name = "username")
    private String username;       // who made the change

    @Column(name = "client_ip")
    private String clientIp;       // where the change came from

    @Column(name = "change_reason")
    private String changeReason;   // optional reason (from request header)
}
```

---

## Custom Revision Listener

```java
public class CustomRevisionEntityListener
    implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        CustomRevisionEntity revision = (CustomRevisionEntity) revisionEntity;

        // 1. Get username from Spring Security
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            revision.setUsername(auth.getName());
        } else {
            revision.setUsername("anonymous");
        }

        // 2. Get client IP from request context
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            String ip = sra.getRequest().getRemoteAddr();
            revision.setClientIp(ip);

            // 3. Get optional change reason from header
            String reason = sra.getRequest().getHeader("X-Change-Reason");
            revision.setChangeReason(reason);
        }
    }
}
```

---

## Soft Delete

```java
@Entity
@SQLDelete(sql = "UPDATE employees SET deleted = true WHERE id = ?")   // override DELETE
@Where(clause = "deleted = false")     // automatically filter out soft-deleted rows
public class Employee {

    @Column(nullable = false)
    private boolean deleted = false;
}
```

| Annotation | Behaviour |
|------------|-----------|
| `@SQLDelete` | Replaces `DELETE FROM employees WHERE id = ?` with `UPDATE employees SET deleted = true WHERE id = ?` |
| `@Where` | Appends `WHERE deleted = false` to ALL queries — soft-deleted rows are invisible to normal JPA operations |

> **Envers tracks soft deletes:** When `deleted = true` is set (via `@SQLDelete`), Envers records a `revtype = MOD` (not DEL) with `deleted = true`. To see a "hard delete" in Envers, explicitly call `entityManager.remove()`.

---

## @NotAudited — Excluding Fields

```java
@NotAudited
private String password;  // password changes not tracked in audit log
```

`@NotAudited` prevents the field from being included in the `employees_aud` snapshot. Use this for:
- Sensitive data (passwords, tokens)
- High-churn fields where history is not needed
- Computed/derived fields

---

## AuditService — Querying History

```java
@Service
@Transactional(readOnly = true)
public class AuditService {

    private AuditReader auditReader() {
        return AuditReaderFactory.get(entityManager);
    }

    /** All revisions for an entity — returns entity snapshot + revision metadata + type */
    public <T> List<RevisionInfo<T>> getRevisions(Class<T> entityClass, Object id) {
        List<Object[]> rows = auditReader().createQuery()
            .forRevisionsOfEntity(entityClass, false, true)
            .add(AuditEntity.id().eq(id))
            .addOrder(AuditEntity.revisionNumber().asc())
            .getResultList();

        return rows.stream().map(row -> {
            T entity                  = entityClass.cast(row[0]);
            CustomRevisionEntity rev  = (CustomRevisionEntity) row[1];
            RevisionType type         = (RevisionType) row[2];
            return new RevisionInfo<>(entity, rev, type);
        }).collect(Collectors.toList());
    }

    /** State of the entity at a specific revision */
    public <T> T getEntityAtRevision(Class<T> entityClass, Object id, Number revNum) {
        return auditReader().find(entityClass, id, revNum);
    }

    /** All entities that were modified in a given revision */
    public List<?> getEntitiesModifiedAtRevision(int revisionNumber) {
        return auditReader().getCrossTypeRevisionChangesReader()
            .findEntities(revisionNumber);
    }

    /** Revisions where a specific field changed */
    public List<Object[]> getRevisionsWhereSalaryChanged(Long employeeId) {
        return auditReader().createQuery()
            .forRevisionsOfEntity(Employee.class, false, true)
            .add(AuditEntity.id().eq(employeeId))
            .add(AuditEntity.property("salary").hasChanged())
            .getResultList();
    }
}
```

---

## Time-Travel Queries

```java
/** Find the state of an employee at a specific point in time */
public Employee getEmployeeAtTime(Long id, Instant timestamp) {
    AuditReader reader = auditReader();

    // Find the revision number that was active at the given timestamp
    Number revisionAtTime = reader.getRevisionNumberForDate(
        Date.from(timestamp));

    return reader.find(Employee.class, id, revisionAtTime);
}

/** Find all employees that existed at a point in time */
public List<Employee> getAllEmployeesAtTime(Instant timestamp) {
    Number revisionAtTime = auditReader().getRevisionNumberForDate(
        Date.from(timestamp));

    return auditReader().createQuery()
        .forEntitiesAtRevision(Employee.class, revisionAtTime)
        .getResultList();
}
```

---

## API Reference

### Employee Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/employees` | Create employee |
| `GET` | `/api/employees` | List all (active) employees |
| `GET` | `/api/employees/{id}` | Get employee by ID |
| `PUT` | `/api/employees/{id}` | Update employee |
| `DELETE` | `/api/employees/{id}` | Soft delete employee |

### Audit Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/audit/employees/{id}/revisions` | All revision history for an employee |
| `GET` | `/api/audit/employees/{id}/revision/{rev}` | Employee state at specific revision |
| `GET` | `/api/audit/employees/{id}/revision-numbers` | List of revision numbers |
| `GET` | `/api/audit/revision/{rev}/metadata` | Who/when/where for a revision |
| `GET` | `/api/audit/employees/{id}/salary-changes` | Revisions where salary changed |

### cURL Examples

**Create employee (with Basic Auth):**
```bash
curl -X POST http://localhost:8103/api/employees \
  -u admin:admin \
  -H "Content-Type: application/json" \
  -H "X-Change-Reason: Initial hire" \
  -d '{
    "firstName": "Jane",
    "lastName": "Smith",
    "email": "jane.smith@company.com",
    "department": "Engineering",
    "position": "Senior Developer",
    "salary": 95000
  }'
```

**Update with change reason:**
```bash
curl -X PUT http://localhost:8103/api/employees/1 \
  -u admin:admin \
  -H "Content-Type: application/json" \
  -H "X-Change-Reason: Annual salary review" \
  -d '{"salary": 105000}'
```

**View revision history:**
```bash
curl http://localhost:8103/api/audit/employees/1/revisions -u admin:admin
```

**Get entity state at revision 2:**
```bash
curl http://localhost:8103/api/audit/employees/1/revision/2 -u admin:admin
```

**H2 Console:** `http://localhost:8103/h2-console` (JDBC URL: `jdbc:h2:mem:auditdb`)
- Check `employees_aud` and `revinfo` tables directly.

---

## Running the Project

```bash
cd /Users/raygapu/purushotham/projects/31-spring-audit-masterclass
./mvnw spring-boot:run
```

Application starts on port **8103** with default credentials `admin/admin`.

---

## Key Learning Points

| Concept | Key Insight |
|---------|-------------|
| **Spring Data JPA auditing** | `@CreatedDate`, `@CreatedBy` etc. require `@EnableJpaAuditing` + `@EntityListeners(AuditingEntityListener.class)` on the entity |
| **`AuditorAware`** | Supplies the current principal to `@CreatedBy`/`@LastModifiedBy`. Reads from `SecurityContextHolder`. |
| **Hibernate Envers** | Automatically creates `{entity}_aud` tables. No extra code — just add `@Audited` to entities |
| **`revtype` values** | `0=ADD, 1=MOD, 2=DEL` — tells you what operation triggered the revision |
| **Custom revision** | Override default `DefaultRevisionEntity` with `@RevisionEntity(Listener.class)` to add fields like username, IP, reason |
| **`RevisionListener`** | Invoked every time a new revision is created — reads from `SecurityContextHolder` and `RequestContextHolder` |
| **`@NotAudited`** | Exclude sensitive/high-churn fields from audit snapshots |
| **`AuditReader`** | `AuditReaderFactory.get(entityManager)` — entry point for all Envers queries |
| **`forRevisionsOfEntity`** | Returns `Object[]` tuples: `[entitySnapshot, revisionEntity, revisionType]` |
| **`AuditEntity.property().hasChanged()`** | Filter revisions to only those where a specific field was changed |
| **Time-travel** | `auditReader().find(Class, id, revisionNumber)` reconstructs the entity's exact state at that revision |
| **`getRevisionNumberForDate`** | Find the active revision at a past timestamp — enables "what did it look like at 9am on Monday?" queries |
| **Soft delete + Envers** | `@SQLDelete` issues an UPDATE not a DELETE — Envers records `revtype=MOD` with `deleted=true`. The record remains in `_aud` forever |
