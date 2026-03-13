# 01 — Spring Boot Data JPA Masterclass

## What Is This Project?

A complete, runnable Spring Boot application that teaches every major feature of **Spring Data JPA** and **Hibernate ORM** through a real university domain: Students, Courses, Departments, Employees, and Payments.

It is not just a demo — it is a **reference implementation** you can run, explore via the H2 console, and call via curl to see exactly how JPA behaves in each scenario.

## Why Does It Exist?

JPA is one of the most misused parts of Spring. Developers commonly hit:
- **N+1 queries** — accessing a lazy collection fires one extra query per row
- **Lost updates** — two threads both read stale data, last write wins silently
- **Wrong query type** — using native SQL when JPQL would be cleaner, or vice versa
- **Missing auditing** — manually setting `createdAt`/`updatedBy` on every save

This project shows the correct solution to each problem with real, working code:

| Problem | Solution shown here |
|---|---|
| N+1 on lazy collections | `@EntityGraph` + `JOIN FETCH` |
| Lost updates | `@Version` (Optimistic Locking) |
| Boilerplate audit fields | `@EnableJpaAuditing` + `AuditableEntity` |
| Loading too many columns | Interface-based Projections |
| Bulk UPDATE/DELETE | `@Modifying` + JPQL |

## How Is It Implemented?

The app is structured in clean layers:

1. **Entities** — model the domain with every JPA mapping annotation
2. **Repositories** — `StudentRepository` contains every query style side-by-side with Javadoc explaining *why* each exists
3. **Services** — `@Transactional` service layer enforces business rules
4. **Controllers** — REST API exposes all service operations with pagination and sorting
5. **Data Seeder** — `DataSeeder` populates H2 on startup so every endpoint works immediately

```
Request → Controller → Service (@Transactional) → Repository → H2 Database
                                                        ↑
                                              (Auditing fills createdDate etc.)
```

---

## Table of Contents
1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Domain Model](#domain-model)
4. [JPA Concepts Covered](#jpa-concepts-covered)
5. [REST API Reference](#rest-api-reference)
6. [Running the Application](#running-the-application)
7. [H2 Console](#h2-console)
8. [Sample Requests](#sample-requests)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `spring-boot-starter-web` | REST API with embedded Tomcat |
| `spring-boot-starter-data-jpa` | Spring Data JPA + Hibernate ORM |
| `spring-boot-starter-validation` | Bean Validation (JSR-380 / Jakarta) |
| `h2` | In-memory database — zero setup required |
| `lombok` 1.18.36 | Reduces boilerplate (Java 21 compatible) |
| `spring-boot-devtools` | Hot reload during development |
| `spring-boot-starter-test` | JUnit 5, Mockito, AssertJ |

| Property | Value |
|---|---|
| **Port** | `8080` |
| **Java** | 21 |
| **Spring Boot** | 3.2.3 |
| **Package** | `com.jpa.masterclass` |
| **DDL** | `create-drop` (schema auto-created, dropped on exit) |

---

## Project Structure

```
src/main/java/com/jpa/masterclass/
│
├── MasterclassApplication.java
│
├── audit/
│   └── AuditableEntity.java          # Abstract base: @CreatedDate, @LastModifiedDate, @CreatedBy
│
├── config/
│   ├── AuditConfig.java              # @EnableJpaAuditing + AuditorAware bean
│   └── DataSeeder.java               # ApplicationRunner — seeds DB on startup
│
├── controller/
│   ├── StudentController.java        # /api/students — full CRUD + enroll/drop
│   ├── CourseController.java         # /api/courses
│   └── DepartmentController.java     # /api/departments + employees
│
├── dto/
│   ├── StudentDto.java               # Response DTO
│   ├── StudentRequest.java           # Request DTO
│   ├── StudentSummaryProjection.java # Interface projection — id, name, email only
│   ├── EmployeeDto.java
│   └── EmployeeRequest.java
│
├── entity/
│   ├── Student.java                  # @Version, @Embedded, @ManyToMany, @NamedQuery
│   ├── StudentProfile.java           # @OneToOne (lazy, cascaded, orphanRemoval)
│   ├── StudentType.java              # Enum: UNDERGRADUATE, GRADUATE, PHD
│   ├── Course.java                   # @ManyToMany inverse side
│   ├── Department.java               # @OneToMany(mappedBy = "department")
│   ├── Employee.java                 # @ManyToOne → Department
│   ├── Address.java                  # @Embeddable value type
│   ├── Payment.java                  # Abstract — SINGLE_TABLE inheritance root
│   ├── CreditCardPayment.java        # Discriminator: CREDIT_CARD
│   ├── BankTransferPayment.java      # Discriminator: BANK_TRANSFER
│   └── PaymentStatus.java
│
├── exception/
│   ├── ResourceNotFoundException.java    # → HTTP 404
│   ├── DuplicateResourceException.java   # → HTTP 409
│   └── GlobalExceptionHandler.java       # @RestControllerAdvice
│
├── repository/
│   ├── StudentRepository.java        # ★ Main teaching file — all query styles
│   ├── CourseRepository.java
│   ├── DepartmentRepository.java
│   ├── EmployeeRepository.java
│   └── PaymentRepository.java
│
└── service/
    ├── StudentService.java           # @Transactional, business rules
    └── DepartmentService.java
```

---

## Domain Model

```
Department ──(1:N)──► Employee
Student ──(1:1)──► StudentProfile
Student ──(M:N)──► Course   [join table: student_courses]

Address    @Embeddable inside Student (street, city, state, zipCode)

Payment  (abstract, SINGLE_TABLE)
  ├── CreditCardPayment  (cardLastFour, cardBrand)
  └── BankTransferPayment (bankName, accountNumber)
```

---

## JPA Concepts Covered

### 1. Repository Hierarchy
```
Repository (marker interface)
  └── CrudRepository<T,ID>              → save, findById, findAll, delete, count
        └── PagingAndSortingRepository  → findAll(Pageable), findAll(Sort)
              └── JpaRepository<T,ID>   → flush, saveAndFlush, deleteInBatch, getById
```
Every method you get for free by extending `JpaRepository` — no SQL needed.

---

### 2. Derived Query Methods
Spring Data parses the method name and generates JPQL automatically:
```java
Optional<Student> findByEmail(String email);
List<Student>     findByLastNameContainingIgnoreCase(String name);
List<Student>     findTop5ByActiveOrderByLastNameAsc(boolean active);
long              countByActive(boolean active);
boolean           existsByEmail(String email);
Page<Student>     findByActive(boolean active, Pageable pageable);
```
Supported keywords: `And`, `Or`, `Between`, `LessThan`, `GreaterThan`, `Like`, `Containing`, `In`, `NotIn`, `IsNull`, `IsNotNull`, `True`, `False`, `OrderBy`, `Top`, `First`, `Distinct`.

---

### 3. Custom JPQL — `@Query`
Uses **entity and field names** (not table/column names):
```java
@Query("SELECT DISTINCT s FROM Student s LEFT JOIN FETCH s.courses WHERE s.active = true")
List<Student> findActiveStudentsWithCourses();  // JOIN FETCH solves N+1

@Query("SELECT s FROM Student s WHERE s.studentType = :type AND s.active = :active")
List<Student> findByTypeAndStatus(@Param("type") StudentType type, @Param("active") boolean active);
```

---

### 4. Native SQL — `@Query(nativeQuery = true)`
Uses actual **table and column names** — for DB-specific features or complex SQL:
```java
@Query(value = "SELECT * FROM students WHERE email = :email", nativeQuery = true)
Optional<Student> findByEmailNative(@Param("email") String email);
```

---

### 5. Named Queries — `@NamedQuery`
Defined on the entity, referenced by `EntityName.methodName`:
```java
// On Student entity:
@NamedQuery(name = "Student.findByLastName",
    query = "SELECT s FROM Student s WHERE s.lastName = :lastName")

// Repository method name matches → Spring calls the NamedQuery:
List<Student> findByLastName(@Param("lastName") String lastName);
```

---

### 6. `@Modifying` — Bulk UPDATE / DELETE
```java
@Modifying(clearAutomatically = true)
@Query("UPDATE Student s SET s.active = :active WHERE s.id = :id")
int updateActiveStatus(@Param("id") Long id, @Param("active") boolean active);

@Modifying(clearAutomatically = true)
@Query("DELETE FROM Student s WHERE s.active = false")
int deleteInactiveStudents();
```
> `clearAutomatically = true` evicts the first-level cache after the bulk op to prevent stale reads.

---

### 7. Pagination & Sorting
```java
// Controller receives page/size/sortBy as query params:
Pageable pageable = PageRequest.of(page, size, Sort.by(sortBy).ascending());
Page<StudentDto> result = studentRepository.findAll(pageable);

// Page<T> contains: content, totalElements, totalPages, number, size, hasNext
```

---

### 8. N+1 Problem & `@EntityGraph`

**The problem** — loading 100 students then accessing `student.getCourses()` fires 101 queries:
```sql
SELECT * FROM students WHERE active = true;        -- 1 query
SELECT * FROM student_courses WHERE student_id = 1; -- query 2
SELECT * FROM student_courses WHERE student_id = 2; -- query 3
... (100 more)
```

**The solution** — `@EntityGraph` forces a JOIN FETCH:
```java
@EntityGraph(attributePaths = {"courses"})
List<Student> findAllByActive(boolean active);
// → SELECT s FROM Student s LEFT JOIN FETCH s.courses WHERE s.active = ?
// Single query, all data loaded
```

---

### 9. Interface-based Projections
Return only the columns you need — Hibernate generates a minimal SELECT:
```java
public interface StudentSummaryProjection {
    Long getId();
    String getFirstName();
    String getLastName();
    String getEmail();
}

// Repository:
List<StudentSummaryProjection> findProjectedByActive(boolean active);
// → SELECT id, first_name, last_name, email FROM students WHERE active = ?
```

---

### 10. Optimistic Locking — `@Version`
Prevents **lost updates** when two requests read the same entity and both try to save:
```java
@Version
private Integer version;
```
- Hibernate adds `WHERE id = ? AND version = ?` to every UPDATE
- If another request already incremented the version → `ObjectOptimisticLockingFailureException` (mapped to HTTP 409)
- Version auto-increments on every successful save

---

### 11. JPA Auditing
Automatically fills audit fields without any manual code:
```java
@EntityListeners(AuditingEntityListener.class)
public abstract class AuditableEntity {
    @CreatedDate   @Column(updatable = false) private LocalDateTime createdDate;
    @LastModifiedDate                         private LocalDateTime lastModifiedDate;
    @CreatedBy     @Column(updatable = false) private String createdBy;
}

// AuditConfig.java enables it:
@Configuration @EnableJpaAuditing
public class AuditConfig {
    @Bean
    public AuditorAware<String> auditorProvider() {
        return () -> Optional.of("system"); // replace with SecurityContext in real apps
    }
}
```

---

### 12. Inheritance — `SINGLE_TABLE`
All `Payment` subclasses share one table. A `payment_type` column discriminates:
```java
@Entity @Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "payment_type")
public abstract class Payment { Long id; BigDecimal amount; PaymentStatus status; }

@Entity @DiscriminatorValue("CREDIT_CARD")
public class CreditCardPayment extends Payment { String cardLastFour; String cardBrand; }

@Entity @DiscriminatorValue("BANK_TRANSFER")
public class BankTransferPayment extends Payment { String bankName; String accountNumber; }
```
**Trade-off:** Best query performance (no JOINs), but subclass-specific columns must be nullable at DB level.

---

### 13. `@Embeddable` Value Types
Reusable value object embedded directly into the owning entity's table:
```java
@Embeddable
public class Address { String street; String city; String state; String zipCode; }

// In Student — mapped as columns in the students table:
@Embedded
@AttributeOverrides({ @AttributeOverride(name = "zipCode", column = @Column(name = "zip_code")) })
private Address address;
```

---

### 14. Transaction Management
```java
@Service
@Transactional(readOnly = true)   // default — no dirty checking overhead
public class StudentService {

    @Transactional   // overrides readOnly for writes
    public StudentDto createStudent(Student student) { ... }

    @Transactional   // enrolling spans multiple repo calls — all or nothing
    public StudentDto enrollInCourse(Long studentId, Long courseId) { ... }
}
```

---

## REST API Reference

### Students — `/api/students`
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/students` | Create student |
| `GET` | `/api/students?page=0&size=10&sortBy=lastName` | Paginated list |
| `GET` | `/api/students/active` | Active students (paginated) |
| `GET` | `/api/students/type/{UNDERGRADUATE\|GRADUATE\|PHD}` | Filter by type |
| `GET` | `/api/students/{id}` | Get by ID |
| `GET` | `/api/students/email/{email}` | Get by email |
| `GET` | `/api/students/summaries` | Projection — id, name, email only |
| `GET` | `/api/students/count` | Count of active students |
| `PUT` | `/api/students/{id}` | Full update |
| `PATCH` | `/api/students/{id}/deactivate` | Soft delete |
| `DELETE` | `/api/students/{id}` | Hard delete |
| `DELETE` | `/api/students/inactive` | Bulk delete all inactive |
| `POST` | `/api/students/{studentId}/courses/{courseId}` | Enroll in course |
| `DELETE` | `/api/students/{studentId}/courses/{courseId}` | Drop course |

### Courses — `/api/courses`
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/courses` | Create |
| `GET` | `/api/courses` | List all |
| `GET` | `/api/courses/{id}` | Get by ID |
| `PUT` | `/api/courses/{id}` | Update |
| `DELETE` | `/api/courses/{id}` | Delete |

### Departments — `/api/departments`
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/departments` | Create |
| `GET` | `/api/departments` | List all |
| `GET` | `/api/departments/{id}` | Get by ID |
| `PUT` | `/api/departments/{id}` | Update |
| `DELETE` | `/api/departments/{id}` | Delete |
| `POST` | `/api/departments/{deptId}/employees` | Add employee |
| `DELETE` | `/api/departments/{deptId}/employees/{empId}` | Remove employee |

---

## Running the Application

### Prerequisites
- Java 21+, Maven 3.6+

```bash
cd 01-spring-jpa-masterclass
mvn spring-boot:run        # starts on http://localhost:8080
mvn test                   # run tests
```

---

## H2 Console

Browse the live database at **http://localhost:8080/h2-console**

| Field | Value |
|---|---|
| JDBC URL | `jdbc:h2:mem:jpadb` |
| Username | `sa` |
| Password | *(leave blank)* |

The `DataSeeder` pre-populates students, courses, and departments so you can query immediately.

---

## Sample Requests

```bash
# Create a student
curl -X POST http://localhost:8080/api/students \
  -H "Content-Type: application/json" \
  -d '{"firstName":"Alice","lastName":"Smith","email":"alice@uni.edu","studentType":"UNDERGRADUATE"}'

# Paginated + sorted list
curl "http://localhost:8080/api/students?page=0&size=5&sortBy=lastName"

# Projection — only id/name/email
curl http://localhost:8080/api/students/summaries

# Enroll student 1 in course 2
curl -X POST http://localhost:8080/api/students/1/courses/2

# Bulk delete inactive students
curl -X DELETE http://localhost:8080/api/students/inactive
```

---

## Key Learning Points

| Concept | File to read |
|---|---|
| All repository query styles | `repository/StudentRepository.java` (heavily commented) |
| N+1 problem & `@EntityGraph` | `StudentRepository` — `findAllByActive`, `findActiveStudentsWithCourses` |
| Optimistic locking | `entity/Student.java` — `@Version` |
| JPA auditing | `audit/AuditableEntity.java`, `config/AuditConfig.java` |
| Inheritance SINGLE_TABLE | `entity/Payment.java` + subclasses |
| Embeddable value type | `entity/Address.java`, used in `Student` |
| `@Modifying` bulk ops | `StudentRepository` — `updateActiveStatus`, `deleteInactiveStudents` |
| Interface projections | `dto/StudentSummaryProjection.java` |
| Transaction management | `service/StudentService.java` |
| Exception handling | `exception/GlobalExceptionHandler.java` |
