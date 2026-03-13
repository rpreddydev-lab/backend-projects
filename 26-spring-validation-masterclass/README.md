# 26 — Spring Validation Masterclass

## What & Why

| Question | Answer |
|----------|--------|
| **What is this project?** | A comprehensive guide to Bean Validation (Jakarta Validation 3.x) in Spring Boot 3, covering built-in constraints, custom annotations, cross-field validation, DB-backed validators, validation groups, and structured error responses. |
| **Why does it matter?** | Input validation is the first line of defence against bad data and security vulnerabilities. Centralised, declarative validation keeps business logic clean and error handling consistent. |
| **Core framework** | Jakarta Validation (Hibernate Validator) + Spring Boot 3 `@Valid` / `@Validated` |
| **Port** | `8098` |
| **Database** | H2 in-memory (`validationdb`) |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Built-in Constraints](#built-in-constraints)
4. [Custom Annotation: @ValidPassword](#custom-annotation-validpassword)
5. [Cross-Field Annotation: @PasswordMatch](#cross-field-annotation-passwordmatch)
6. [DB-Backed Annotation: @UniqueEmail](#db-backed-annotation-uniqueemail)
7. [Phone Validation: @ValidPhone](#phone-validation-validphone)
8. [Cross-Field Date Range: @ValidDateRange](#cross-field-date-range-validdaterange)
9. [Validation Groups: OnCreate / OnUpdate](#validation-groups-oncreate--onupdate)
10. [@GroupSequence: RegistrationSequence](#groupsequence-registrationsequence)
11. [DTOs: RegistrationRequest & OrderRequest](#dtos-registrationrequest--orderrequest)
12. [@Valid vs @Validated](#valid-vs-validated)
13. [Global Exception Handler](#global-exception-handler)
14. [API Reference](#api-reference)
15. [Running the Project](#running-the-project)
16. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
HTTP Request
     │
     ▼
┌──────────────────────────────────────────────────────┐
│                   @RestController                     │
│   @Valid / @Validated triggers Bean Validation        │
└───────────────────────┬──────────────────────────────┘
                        │  ConstraintViolation
                        ▼
┌──────────────────────────────────────────────────────┐
│              Jakarta Validator Engine                 │
│                                                       │
│  ┌──────────────┐   ┌────────────────────────────┐  │
│  │ Built-in     │   │ Custom Validators           │  │
│  │ @NotBlank    │   │ @ValidPassword   (regex)    │  │
│  │ @Email       │   │ @PasswordMatch   (cross-fld)│  │
│  │ @Min / @Max  │   │ @UniqueEmail     (DB-backed)│  │
│  │ @Past @Future│   │ @ValidPhone      (regex)    │  │
│  │ @Size        │   │ @ValidDateRange  (cross-fld)│  │
│  └──────────────┘   └────────────────────────────┘  │
│                                                       │
│  Validation Groups: Default → OnCreate → OnUpdate     │
│  @GroupSequence: RegistrationSequence                 │
└───────────────────────┬──────────────────────────────┘
                        │  if violations found
                        ▼
┌──────────────────────────────────────────────────────┐
│         @RestControllerAdvice (GlobalExceptionHandler)│
│  MethodArgumentNotValidException → 400 JSON body     │
│  ConstraintViolationException    → 400 JSON body     │
└──────────────────────────────────────────────────────┘
```

---

## Project Structure

```
src/main/java/com/validation/
├── annotation/
│   ├── ValidPassword.java       # Field-level regex constraint
│   ├── PasswordMatch.java       # Class-level cross-field constraint
│   ├── UniqueEmail.java         # Field-level DB-backed constraint
│   ├── ValidPhone.java          # Field-level phone regex constraint
│   └── ValidDateRange.java      # Class-level date range constraint
├── validator/
│   ├── PasswordValidator.java
│   ├── PasswordMatchValidator.java
│   ├── UniqueEmailValidator.java
│   ├── PhoneNumberValidator.java
│   └── DateRangeValidator.java
├── groups/
│   ├── OnCreate.java            # POST validation group
│   ├── OnUpdate.java            # PUT/PATCH validation group
│   └── RegistrationSequence.java  # @GroupSequence ordering
├── dto/
│   ├── RegistrationRequest.java # All custom + built-in constraints
│   ├── OrderRequest.java        # @ValidDateRange + nested @Valid
│   └── ValidationErrorResponse.java
├── controller/
│   ├── UserController.java
│   └── OrderController.java
├── exception/
│   └── GlobalExceptionHandler.java
├── model/
│   ├── User.java
│   └── Address.java
├── repository/
│   └── UserRepository.java
└── service/
    └── UserService.java
```

---

## Built-in Constraints

Jakarta Validation provides a rich set of ready-to-use constraints. The project demonstrates the most commonly used ones across its DTOs.

### Common Constraint Reference

| Annotation | Validates | Null behaviour |
|------------|-----------|----------------|
| `@NotNull` | value != null | fails on null |
| `@NotBlank` | non-null, non-empty after trim | fails on null |
| `@NotEmpty` | non-null, non-empty collection/string | fails on null |
| `@Size(min, max)` | String length or collection size | passes null |
| `@Min(value)` | number ≥ value | passes null |
| `@Max(value)` | number ≤ value | passes null |
| `@DecimalMin / @DecimalMax` | BigDecimal / numeric | passes null |
| `@Email` | valid email format | passes null |
| `@Pattern(regexp)` | String matches regex | passes null |
| `@Past` | date in the past | passes null |
| `@Future` | date in the future | passes null |
| `@FutureOrPresent` | today or future | passes null |
| `@Positive` | number > 0 | passes null |
| `@Negative` | number < 0 | passes null |

> **Best practice:** Combine `@NotNull` / `@NotBlank` with `@Size`, `@Min`, etc. because most constraints pass `null` silently.

---

## Custom Annotation: @ValidPassword

### The Annotation

```java
@Documented
@Constraint(validatedBy = PasswordValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword {
    String message() default "Password must be 8-50 chars with upper, lower, digit and special character";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

Key points:
- `@Constraint(validatedBy = ...)` — links the annotation to its `ConstraintValidator` implementation
- Three mandatory attributes: `message`, `groups`, `payload` — required by the spec
- `@Target(FIELD, PARAMETER)` — applies to fields and method parameters

### The Validator

```java
public class PasswordValidator implements ConstraintValidator<ValidPassword, String> {

    private static final Pattern PASSWORD_PATTERN = Pattern.compile(
        "^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,50}$"
    );

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        if (password == null) return true;  // let @NotNull handle null
        return PASSWORD_PATTERN.matcher(password).matches();
    }
}
```

### Regex Explained

| Lookahead | Rule enforced |
|-----------|---------------|
| `(?=.*[A-Z])` | At least one uppercase letter |
| `(?=.*[a-z])` | At least one lowercase letter |
| `(?=.*\d)` | At least one digit |
| `(?=.*[@$!%*?&])` | At least one special character |
| `[A-Za-z\d@$!%*?&]{8,50}` | Total length 8–50 characters |

> **Null handling pattern:** Return `true` for `null` and let `@NotBlank`/`@NotNull` handle the null case. This makes each validator responsible for only one concern.

### Usage in DTO

```java
public class RegistrationRequest {
    @NotBlank(message = "Password is required")
    @ValidPassword
    private String password;
}
```

---

## Cross-Field Annotation: @PasswordMatch

When validation logic spans multiple fields of the same object, you need a **class-level constraint** (`@Target(TYPE)`).

### The Annotation

```java
@Documented
@Constraint(validatedBy = PasswordMatchValidator.class)
@Target({ElementType.TYPE})   // CLASS-LEVEL — not field!
@Retention(RetentionPolicy.RUNTIME)
public @interface PasswordMatch {
    String message() default "Passwords do not match";
    String passwordField()        default "password";
    String confirmPasswordField() default "confirmPassword";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

Custom attributes `passwordField` / `confirmPasswordField` make the validator reusable on any DTO with different field names.

### The Validator

```java
public class PasswordMatchValidator implements ConstraintValidator<PasswordMatch, Object> {
    private String passwordField;
    private String confirmPasswordField;

    @Override
    public void initialize(PasswordMatch annotation) {
        this.passwordField = annotation.passwordField();
        this.confirmPasswordField = annotation.confirmPasswordField();
    }

    @Override
    public boolean isValid(Object obj, ConstraintValidatorContext context) {
        BeanWrapperImpl wrapper = new BeanWrapperImpl(obj);
        Object password        = wrapper.getPropertyValue(passwordField);
        Object confirmPassword = wrapper.getPropertyValue(confirmPasswordField);

        boolean valid = password != null && password.equals(confirmPassword);
        if (!valid) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(
                    context.getDefaultConstraintMessageTemplate())
                .addPropertyNode(confirmPasswordField)  // error on the confirm field
                .addConstraintViolation();
        }
        return valid;
    }
}
```

### Key Techniques

| Technique | Purpose |
|-----------|---------|
| `BeanWrapperImpl` | Reflective access to bean properties by name — no need to hardcode field names |
| `disableDefaultConstraintViolation()` | Suppress the default class-level error |
| `addPropertyNode(field)` | Attach the violation to a specific field (better client UX) |
| Custom annotation attributes | Reusable on any DTO — `@PasswordMatch(passwordField = "pwd", confirmPasswordField = "confirmPwd")` |

### Usage

```java
@PasswordMatch  // uses defaults: passwordField="password", confirmPasswordField="confirmPassword"
public class RegistrationRequest {
    @ValidPassword
    private String password;

    private String confirmPassword;
}
```

---

## DB-Backed Annotation: @UniqueEmail

Some validation rules require a database query. Spring Boot automatically manages validator beans so `@Autowired` works inside validators.

### The Annotation

```java
@Documented
@Constraint(validatedBy = UniqueEmailValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface UniqueEmail {
    String message() default "Email address is already registered";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

### The Validator

```java
public class UniqueEmailValidator implements ConstraintValidator<UniqueEmail, String> {

    @Autowired
    private UserRepository userRepository;  // Spring-managed injection

    @Override
    public boolean isValid(String email, ConstraintValidatorContext context) {
        if (email == null || email.isBlank()) return true; // let @NotBlank/@Email handle
        return !userRepository.existsByEmailIgnoreCase(email);
    }
}
```

> **How Spring injection works in validators:** When using Spring Boot, the `LocalValidatorFactoryBean` is the default `ValidatorFactory`. It delegates constraint creation to Spring, so `@Autowired` fields in validators are populated automatically — no extra config needed.

### Repository

```java
public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByEmailIgnoreCase(String email);
}
```

---

## Phone Validation: @ValidPhone

```java
@Documented
@Constraint(validatedBy = PhoneNumberValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPhone {
    String message() default "Invalid phone number format";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

### The Validator

```java
public class PhoneNumberValidator implements ConstraintValidator<ValidPhone, String> {

    private static final Pattern PHONE_PATTERN = Pattern.compile(
        "^(\\+\\d{1,3}[\\s-]?)?(\\(?\\d{1,4}\\)?[\\s.-]?)?\\d{3}[\\s.-]?\\d{4}$"
    );

    @Override
    public boolean isValid(String phone, ConstraintValidatorContext context) {
        if (phone == null || phone.isBlank()) return true;
        return PHONE_PATTERN.matcher(phone.trim()).matches();
    }
}
```

### Accepted Phone Formats

| Format | Example |
|--------|---------|
| E.164 international | `+1-555-123-4567` |
| UK format | `+44 20 1234 5678` |
| US local with dashes | `555-123-4567` |
| US with parens | `(555) 123-4567` |
| Digits only | `5551234567` |

---

## Cross-Field Date Range: @ValidDateRange

### The Annotation

```java
@Documented
@Constraint(validatedBy = DateRangeValidator.class)
@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidDateRange {
    String message()    default "End date must be after start date";
    String startField() default "startDate";
    String endField()   default "endDate";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

### The Validator

```java
public class DateRangeValidator implements ConstraintValidator<ValidDateRange, Object> {
    private String startField;
    private String endField;

    @Override
    public void initialize(ValidDateRange annotation) {
        this.startField = annotation.startField();
        this.endField   = annotation.endField();
    }

    @Override
    public boolean isValid(Object obj, ConstraintValidatorContext context) {
        if (obj == null) return true;

        BeanWrapperImpl wrapper = new BeanWrapperImpl(obj);
        Object startValue = wrapper.getPropertyValue(startField);
        Object endValue   = wrapper.getPropertyValue(endField);

        if (startValue == null || endValue == null) return true; // let @NotNull handle

        if (startValue instanceof LocalDate start && endValue instanceof LocalDate end) {
            boolean valid = end.isAfter(start);
            if (!valid) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate(
                    context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode(endField)
                    .addConstraintViolation();
            }
            return valid;
        }
        return true;
    }
}
```

### Usage

```java
@ValidDateRange(startField = "startDate", endField = "deliveryDate",
                message = "Delivery date must be after start date")
public class OrderRequest {
    @FutureOrPresent
    private LocalDate startDate;

    @Future
    private LocalDate deliveryDate;
}
```

---

## Validation Groups: OnCreate / OnUpdate

Validation groups let you apply different constraint rules depending on the operation (create vs update).

### Group Interfaces

```java
// Applied on POST (creating new resource)
public interface OnCreate {}

// Applied on PUT/PATCH (updating existing resource)
public interface OnUpdate {}
```

Group interfaces are **marker interfaces** — they contain no methods. They're used purely as type tokens.

### Assigning Constraints to Groups

```java
public class UserUpdateRequest {

    // Always validated (Default group)
    @NotBlank
    @Email
    private String email;

    // Only validated on create — unique email check is irrelevant for updates
    @UniqueEmail(groups = OnCreate.class)
    private String email;

    // Only on update — ID must be present
    @NotNull(groups = OnUpdate.class)
    @Positive(groups = OnUpdate.class)
    private Long id;

    // Both create and update need valid password if provided
    @ValidPassword(groups = {OnCreate.class, OnUpdate.class})
    private String password;
}
```

### Controller Usage

```java
@PostMapping("/users")
public ResponseEntity<User> create(
    @RequestBody @Validated(OnCreate.class) UserRequest request) { ... }

@PutMapping("/users/{id}")
public ResponseEntity<User> update(
    @RequestBody @Validated(OnUpdate.class) UserRequest request) { ... }
```

> **`@Valid` vs `@Validated(Group.class)`:** `@Valid` triggers the `Default` group only. `@Validated(OnCreate.class)` triggers only the specified group. To run both Default + OnCreate use `@Validated({Default.class, OnCreate.class})` or a `@GroupSequence`.

---

## @GroupSequence: RegistrationSequence

`@GroupSequence` defines the **order** in which validation groups execute and enables **fail-fast phase ordering** — if one group fails, the next group is not evaluated.

```java
@GroupSequence({Default.class, OnCreate.class})
public interface RegistrationSequence {}
```

### How It Works

```
Request arrives
      │
      ▼
Phase 1: Default group (all built-in constraints)
      │
      ├── FAIL → Stop here, return errors (OnCreate never runs)
      │
      └── PASS
            │
            ▼
      Phase 2: OnCreate group (@UniqueEmail DB check)
            │
            ├── FAIL → Return 400 with email duplicate error
            │
            └── PASS → continue to controller
```

### Benefits

1. **Performance:** Skip expensive DB queries (`@UniqueEmail`) when basic validation already fails
2. **Clarity:** Errors are returned in logical order (format errors before business-rule errors)
3. **Reusability:** `RegistrationSequence` encapsulates the ordered group combination

### Controller Usage

```java
@PostMapping("/register")
public ResponseEntity<User> register(
    @RequestBody @Validated(RegistrationSequence.class) RegistrationRequest req) {
    // Only reaches here if ALL phases pass
}
```

---

## DTOs: RegistrationRequest & OrderRequest

### RegistrationRequest — All Constraint Types

```java
@PasswordMatch   // class-level cross-field
public class RegistrationRequest {

    @NotBlank(message = "First name is required")
    @Size(min = 2, max = 50)
    private String firstName;

    @NotBlank(message = "Email is required")
    @Email
    @UniqueEmail    // DB-backed
    private String email;

    @NotBlank(message = "Password is required")
    @ValidPassword  // custom regex
    private String password;

    @NotBlank(message = "Confirm password is required")
    private String confirmPassword;  // cross-field comparison via @PasswordMatch

    @ValidPhone
    private String phone;

    @NotNull
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    @Min(18) @Max(120)
    private Integer age;

    @Valid          // triggers nested validation on Address
    @NotNull
    private Address address;
}
```

### OrderRequest — Nested Collection Validation

```java
@ValidDateRange(startField = "startDate", endField = "deliveryDate",
                message = "Delivery date must be after start date")
public class OrderRequest {

    @NotBlank @Size(max = 100)
    private String customerName;

    @NotBlank @Email
    private String customerEmail;

    @NotNull @FutureOrPresent
    private LocalDate startDate;

    @NotNull @Future
    private LocalDate deliveryDate;

    @NotNull
    @Size(min = 1, message = "Order must contain at least one item")
    @Valid                       // validates EACH OrderItem in the list
    private List<OrderItem> items;

    @DecimalMin("0.00") @DecimalMax("100.00")
    private BigDecimal discountPercent = BigDecimal.ZERO;

    // ─── Nested DTO ───────────────────────────────────────────────────
    public static class OrderItem {
        @NotBlank
        private String productName;

        @NotNull @Min(1) @Max(1000)
        private Integer quantity;

        @NotNull @DecimalMin("0.01")
        private BigDecimal unitPrice;
    }
}
```

> **`@Valid` on collections:** When `@Valid` is placed on a `List<OrderItem>`, the validator recursively validates each element in the list. Without `@Valid`, the list is only checked for `@Size` but inner objects are not validated.

---

## @Valid vs @Validated

| Feature | `@Valid` (Jakarta) | `@Validated` (Spring) |
|---------|-------------------|----------------------|
| Origin | Jakarta Validation 3.x spec | Spring Framework |
| Group support | No — only `Default` group | Yes — `@Validated(OnCreate.class)` |
| Cascading nested | Yes — `@Valid` on field cascades | Yes |
| On path/query params | No (must use `@Validated` on class) | Yes when class annotated `@Validated` |
| Exception thrown | `MethodArgumentNotValidException` | `ConstraintViolationException` |
| Use case | Standard `@RequestBody` validation | Groups + method-level validation |

### Method-Level Constraints with @Validated

```java
@RestController
@Validated   // ← enables constraint annotations on path variables / request params
public class UserController {

    @GetMapping("/users/{id}")
    public User getUser(
        @PathVariable @Positive(message = "ID must be positive") Long id) {
        // If id <= 0, throws ConstraintViolationException (not MethodArgumentNotValidException)
    }
}
```

---

## Global Exception Handler

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * @Valid / @Validated on @RequestBody
     * Thrown: MethodArgumentNotValidException
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationErrorResponse> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex) {

        List<Violation> violations = ex.getBindingResult()
            .getAllErrors()
            .stream()
            .map(error -> {
                String field         = (error instanceof FieldError fe) ? fe.getField() : error.getObjectName();
                String message       = error.getDefaultMessage();
                Object rejectedValue = (error instanceof FieldError fe) ? fe.getRejectedValue() : null;
                return new Violation(field, message, rejectedValue);
            })
            .sorted((a, b) -> a.getField().compareTo(b.getField()))
            .collect(Collectors.toList());

        return ResponseEntity.status(400)
            .body(new ValidationErrorResponse(400, "Validation Failed", violations));
    }

    /**
     * @Validated on class + constraint annotations on @PathVariable / @RequestParam
     * Thrown: ConstraintViolationException
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ValidationErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex) {

        List<Violation> violations = ex.getConstraintViolations()
            .stream()
            .map(cv -> {
                String field = cv.getPropertyPath().toString();
                return new Violation(field, cv.getMessage(), cv.getInvalidValue());
            })
            .collect(Collectors.toList());

        return ResponseEntity.status(400)
            .body(new ValidationErrorResponse(400, "Constraint Violation", violations));
    }
}
```

### Error Response Format

```json
{
  "status": 400,
  "message": "Validation Failed",
  "violations": [
    {
      "field": "confirmPassword",
      "message": "Passwords do not match",
      "rejectedValue": "wrongpass"
    },
    {
      "field": "email",
      "message": "Email address is already registered",
      "rejectedValue": "existing@example.com"
    },
    {
      "field": "password",
      "message": "Password must be 8-50 chars with upper, lower, digit and special character",
      "rejectedValue": "weak"
    }
  ]
}
```

---

## API Reference

### User Endpoints

| Method | Path | Body | Description |
|--------|------|------|-------------|
| `POST` | `/api/users/register` | `RegistrationRequest` | Register a new user |
| `GET` | `/api/users` | — | List all users |
| `GET` | `/api/users/{id}` | — | Get user by ID (`@Positive`) |
| `DELETE` | `/api/users/{id}` | — | Delete user by ID |

### Order Endpoints

| Method | Path | Body | Description |
|--------|------|------|-------------|
| `POST` | `/api/orders` | `OrderRequest` | Create new order |

### cURL Examples

**Valid registration:**
```bash
curl -X POST http://localhost:8098/api/users/register \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "John",
    "lastName": "Doe",
    "email": "john.doe@example.com",
    "password": "Secure@123",
    "confirmPassword": "Secure@123",
    "phone": "+1-555-123-4567",
    "dateOfBirth": "1990-05-15",
    "age": 34,
    "address": {
      "street": "123 Main St",
      "city": "Springfield",
      "zipCode": "12345",
      "country": "US"
    }
  }'
```

**Weak password (triggers @ValidPassword + @PasswordMatch):**
```bash
curl -X POST http://localhost:8098/api/users/register \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "Jane",
    "email": "jane@example.com",
    "password": "weak",
    "confirmPassword": "different"
  }'
# → 400: password fails regex, confirmPassword mismatch
```

**Invalid path variable (triggers @Positive via @Validated on class):**
```bash
curl http://localhost:8098/api/users/-5
# → 400: User ID must be positive
```

**Invalid date range:**
```bash
curl -X POST http://localhost:8098/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerName": "Acme Corp",
    "customerEmail": "orders@acme.com",
    "startDate": "2025-12-31",
    "deliveryDate": "2025-01-01",
    "items": [{"productName": "Widget", "quantity": 5, "unitPrice": 9.99}]
  }'
# → 400: deliveryDate must be after startDate
```

### H2 Console

Access the in-memory database at: `http://localhost:8098/h2-console`
- JDBC URL: `jdbc:h2:mem:validationdb`

---

## Running the Project

```bash
cd /Users/raygapu/purushotham/projects/26-spring-validation-masterclass

# Run with Maven
./mvnw spring-boot:run

# Or build and run jar
./mvnw clean package -DskipTests
java -jar target/*.jar
```

The application starts on port **8098**.

---

## Configuration Reference

```yaml
# application.yml
server:
  port: 8098

spring:
  application:
    name: spring-validation-masterclass
  datasource:
    url: jdbc:h2:mem:validationdb
    driver-class-name: org.h2.Driver
  jpa:
    hibernate:
      ddl-auto: create-drop
    show-sql: true
    defer-datasource-initialization: true
  h2:
    console:
      enabled: true

management:
  endpoints:
    web:
      exposure:
        include: health,info
```

---

## Key Learning Points

| Concept | Key Insight |
|---------|-------------|
| **ConstraintValidator lifecycle** | Validators are Spring beans — `@Autowired` works for DB-backed validators via `LocalValidatorFactoryBean` |
| **Null handling** | Built-in constraints (`@Size`, `@Min`) pass null silently — always pair with `@NotNull` / `@NotBlank`. Custom validators should also return `true` for null and let dedicated constraints handle it |
| **Class-level vs field-level** | Use `@Target(TYPE)` for cross-field constraints; use `@Target(FIELD)` for single-field constraints |
| **`BeanWrapperImpl` reflection** | Enables cross-field validators to access properties by name — making the validator reusable across different DTOs |
| **Error node placement** | `context.addPropertyNode(fieldName)` attaches class-level violation to a specific field — greatly improves client UX |
| **Validation groups** | `OnCreate` / `OnUpdate` — apply different constraints on POST vs PUT without duplicating DTOs |
| **@GroupSequence** | Defines evaluation order; earlier group failure stops later groups — use to skip expensive DB checks when basic validation fails |
| **`@Valid` vs `@Validated`** | `@Valid` = spec standard, Default group only. `@Validated` = Spring extension, supports groups + method-level constraints |
| **Nested collection validation** | `@Valid` on `List<T>` field cascades validation into each element |
| **Exception types** | `MethodArgumentNotValidException` for `@RequestBody`; `ConstraintViolationException` for path/query params via `@Validated` class |
| **`defer-datasource-initialization: true`** | Ensures `data.sql` / schema runs after JPA creates tables when using H2 + Hibernate `create-drop` |
| **Constraint composition** | Multiple constraints on the same field execute independently — all violations are collected (not fail-fast by default) |
