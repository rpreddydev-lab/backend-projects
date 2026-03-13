# 18 — Spring i18n REST API

## What Is This Project?

A **locale-aware REST API** built on Spring Boot 3.2 that demonstrates internationalization
for a **frontend-separated architecture** — the Spring backend returns localized JSON responses
and the locale is driven by the `Accept-Language` header (or `?lang=` param), not server-side
template rendering.

Designed to pair with a **Vite/React/Vue frontend** — CORS is pre-configured for Vite's dev
server (`http://localhost:5173`).

Supported locales: **English (en), French (fr), German (de), Spanish (es), Arabic (ar)**.

> See project [17-spring-i18n-masterclass](../17-spring-i18n-masterclass) for the Thymeleaf
> server-side rendering version of the same concepts.

---

## Key Difference vs Project 17

| Aspect | 17 — i18n Masterclass | 18 — i18n REST API |
|---|---|---|
| Rendering | Thymeleaf server-side templates | JSON REST API |
| Frontend | Embedded in Spring | Separate Vite/React/Vue app |
| Port | 8080 | 8081 |
| CORS | Not needed | Configured for `localhost:5173` |
| Locale persistence | Cookie/Session resolvers useful | Accept-Language header preferred |
| RTL | `dir="rtl"` in HTML | `isRtl: true` JSON field |
| Templates | `.html` in `resources/templates/` | None |

---

## How It Works

```
Frontend (Vite / React)                Spring REST API (port 8081)
─────────────────────────────          ─────────────────────────────────

fetch('/api/greeting/welcome           CorsFilter
  ?name=Alice', {                  ──► allows localhost:5173
  headers: {
    'Accept-Language': 'fr'            AcceptHeaderLocaleResolver
  }                              ──►   Locale = fr_FR
})
                                       GreetingController.welcome()
                                  ──►  messageSource.getMessage(
                                         "greeting.welcome",
                                         ["Alice"], fr)

                                       → "Bienvenue, Alice !"

HTTP/1.1 200 OK                        ◄──────────────────────────────
Content-Language: fr
{
  "status": "OK",
  "locale": "fr",
  "data": {
    "message": "Bienvenue, Alice !",
    "name": "Alice"
  }
}
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [Accept-Language Header](#1-accept-language-header)
   - [MessageService — Safe MessageSource Wrapper](#2-messageservice--safe-messagesource-wrapper)
   - [ApiResponse — Locale-Aware Envelope](#3-apiresponse--locale-aware-envelope)
   - [CORS Configuration for Frontend](#4-cors-configuration-for-frontend)
   - [Locale-Aware Formatting Response](#5-locale-aware-formatting-response)
   - [Localized Validation Errors in JSON](#6-localized-validation-errors-in-json)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Frontend Integration Example](#frontend-integration-example)
7. [Configuration Reference](#configuration-reference)
8. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| spring-boot-starter-web | 3.2.3 | REST controllers, `Accept-Language` locale resolution |
| spring-boot-starter-validation | 3.2.3 | Bean Validation with localized error messages |
| Java | 21 | `NumberFormat`, `DateTimeFormatter.ofLocalizedDate()` |

No Thymeleaf — this is a pure REST API.

---

## Project Structure

```
18-spring-i18n-rest-api/
└── src/main/
    ├── java/com/i18n/
    │   ├── config/
    │   │   ├── I18nConfig.java           # MessageSource, LocaleResolver, LocaleChangeInterceptor
    │   │   ├── I18nProperties.java       # @ConfigurationProperties for i18n.* settings
    │   │   └── CorsConfig.java           # CORS filter for Vite dev server
    │   ├── controller/
    │   │   ├── GreetingController.java   # /api/greeting — localized greetings
    │   │   ├── ProductController.java    # /api/products — localized product messages
    │   │   ├── FormattingController.java # /api/formatting — currency, date, number
    │   │   └── UserController.java       # /api/users — localized validation errors
    │   ├── service/
    │   │   ├── MessageService.java       # Safe wrapper: getMessage with fallback
    │   │   └── FormattingService.java    # NumberFormat, DateTimeFormatter per locale
    │   ├── dto/
    │   │   ├── ApiResponse.java          # Envelope: {status, locale, data}
    │   │   ├── FormattingResponse.java   # {currency, number, date, percent, isRtl}
    │   │   ├── ProductDto.java           # Product with validation annotations
    │   │   └── UserDto.java              # User with i18n validation messages
    │   └── exception/
    │       └── GlobalExceptionHandler.java  # Returns localized validation errors as JSON
    └── resources/
        ├── messages/
        │   ├── messages.properties       # Default/fallback bundle
        │   ├── messages_en.properties
        │   ├── messages_fr.properties
        │   ├── messages_de.properties
        │   ├── messages_es.properties
        │   └── messages_ar.properties
        └── application.yml               # port 8081; resolver-type: accept-header
```

---

## Core Concepts

### 1. Accept-Language Header

The REST API uses `Accept-Language` — the standard HTTP mechanism for language negotiation.
No cookies, no sessions — stateless and friendly for APIs.

```http
GET /api/greeting/welcome?name=Alice HTTP/1.1
Accept-Language: fr-FR,fr;q=0.9,en;q=0.8

HTTP/1.1 200 OK
Content-Language: fr
{
  "status": "OK",
  "locale": "fr",
  "data": { "message": "Bienvenue, Alice !", "name": "Alice" }
}
```

**Locale resolution order in the custom `AcceptHeaderLocaleResolver`:**
1. `?lang=fr` query parameter (highest priority — for quick testing)
2. `Accept-Language` header
3. Default locale (`en`)

```java
// From I18nConfig.java
return new AcceptHeaderLocaleResolver() {
    @Override
    public Locale resolveLocale(HttpServletRequest request) {
        String lang = request.getParameter("lang");
        if (StringUtils.hasText(lang)) {
            Locale requested = Locale.forLanguageTag(lang);
            return supported.contains(requested) ? requested : defaultLocale;
        }
        return super.resolveLocale(request);  // standard Accept-Language parsing
    }
};
```

---

### 2. MessageService — Safe MessageSource Wrapper

A thin wrapper around `MessageSource` that returns the key itself (instead of throwing)
when a message is not found — prevents `NoSuchMessageException` from breaking API responses:

```java
@Service
public class MessageService {

    private final MessageSource messageSource;

    public MessageService(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    /** Get message; falls back to the key itself if not found. */
    public String getMessage(String key, Locale locale, Object... args) {
        try {
            return messageSource.getMessage(key, args, locale);
        } catch (NoSuchMessageException e) {
            return key;  // fail gracefully — return the key as display text
        }
    }
}
```

**Usage in controllers:**
```java
@GetMapping("/welcome")
public ResponseEntity<ApiResponse<Map<String, String>>> welcome(
        @RequestParam(defaultValue = "World") String name,
        Locale locale) {
    // locale is injected by Spring from the LocaleResolver
    String welcome = messageService.getMessage("greeting.welcome", locale, name);
    return ResponseEntity.ok(ApiResponse.ok(
            Map.of("message", welcome, "name", name),
            locale.toLanguageTag()
    ));
}
```

---

### 3. ApiResponse — Locale-Aware Envelope

All REST responses are wrapped in an `ApiResponse` envelope that includes the resolved locale
so the frontend knows which language was applied:

```java
public record ApiResponse<T>(
    String status,        // "OK" or "ERROR"
    String locale,        // "fr", "de-DE", "ar"
    T data,               // the actual response body
    String message        // optional message field
) {
    public static <T> ApiResponse<T> ok(T data, String locale) {
        return new ApiResponse<>("OK", locale, data, null);
    }
    public static <T> ApiResponse<T> error(T data, String locale, String message) {
        return new ApiResponse<>("ERROR", locale, data, message);
    }
}
```

**Response examples:**

```json
// GET /api/greeting?lang=es
{
  "status": "OK",
  "locale": "es",
  "data": { "message": "Hola" }
}

// GET /api/formatting?lang=de
{
  "status": "OK",
  "locale": "de",
  "data": {
    "localeName": "Deutsch (Deutschland)",
    "languageTag": "de",
    "currency": "1.234.567,89 €",
    "number": "9.876.543,21",
    "date": "12. März 2026",
    "percent": "75 %",
    "isRtl": false
  }
}
```

---

### 4. CORS Configuration for Frontend

The API allows cross-origin requests from the Vite development server:

```java
@Bean
public CorsFilter corsFilter() {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(List.of(
            "http://localhost:5173",   // Vite dev server
            "http://localhost:4173"    // Vite preview server
    ));
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("*"));
    config.setExposedHeaders(List.of("Content-Language"));   // expose to frontend JS
    config.setAllowCredentials(true);
    config.setMaxAge(3600L);   // preflight cache duration

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return new CorsFilter(source);
}
```

**Frontend JavaScript (React/Vue):**
```javascript
const response = await fetch('http://localhost:8081/api/greeting/welcome?name=Alice', {
    headers: {
        'Accept-Language': 'fr'
    },
    credentials: 'include'  // needed because allowCredentials=true
});
const data = await response.json();
console.log(data.data.message);       // "Bienvenue, Alice !"
console.log(response.headers.get('Content-Language')); // "fr"
```

---

### 5. Locale-Aware Formatting Response

```java
@GetMapping("/api/formatting")
public ResponseEntity<ApiResponse<FormattingResponse>> formatting(Locale locale) {
    FormattingResponse fmt = formattingService.format(locale);
    return ResponseEntity.ok(ApiResponse.ok(fmt, locale.toLanguageTag()));
}
```

The `FormattingService` uses Java's `NumberFormat` and `DateTimeFormatter`:

```java
public FormattingResponse format(Locale locale) {
    return new FormattingResponse(
        locale.getDisplayName(locale),                          // "English (United States)"
        locale.toLanguageTag(),                                 // "en-US"
        NumberFormat.getCurrencyInstance(locale).format(SAMPLE),// "$1,234,567.89"
        NumberFormat.getNumberInstance(locale).format(BIG),     // "9,876,543.21"
        SAMPLE_DATE.format(DateTimeFormatter                    // "March 12, 2026"
            .ofLocalizedDate(FormatStyle.LONG).withLocale(locale)),
        NumberFormat.getPercentInstance(locale).format(0.755),  // "75%"
        Set.of("ar","he","fa","ur").contains(locale.getLanguage()) // isRtl
    );
}
```

---

### 6. Localized Validation Errors in JSON

Bean Validation constraint messages reference bundle keys via `{key}` syntax:

```java
public record UserDto(
    @NotBlank(message = "{validation.name.blank}")
    String name,

    @Email(message = "{validation.email.invalid}")
    String email,

    @Min(value = 18, message = "{validation.age.min}")
    Integer age
) {}
```

```properties
# messages_fr.properties
validation.name.blank=Le nom ne doit pas être vide
validation.email.invalid=L'adresse e-mail est invalide
validation.age.min=L'âge minimum est de {value} ans
```

**GlobalExceptionHandler returns localized errors:**
```java
@ExceptionHandler(MethodArgumentNotValidException.class)
public ResponseEntity<ApiResponse<Map<String, List<String>>>> handleValidation(
        MethodArgumentNotValidException ex, Locale locale) {

    Map<String, List<String>> fieldErrors = ex.getBindingResult()
            .getFieldErrors().stream()
            .collect(Collectors.groupingBy(
                    FieldError::getField,
                    Collectors.mapping(FieldError::getDefaultMessage, Collectors.toList())
            ));
    return ResponseEntity.badRequest()
            .body(ApiResponse.error(fieldErrors, locale.toLanguageTag(), "Validation failed"));
}
```

**Response when validation fails (locale=fr):**
```json
POST /api/users HTTP/1.1
Accept-Language: fr
{"name": "", "email": "invalid", "age": 10}

HTTP/1.1 400 Bad Request
{
  "status": "ERROR",
  "locale": "fr",
  "message": "Validation failed",
  "data": {
    "name":  ["Le nom ne doit pas être vide"],
    "email": ["L'adresse e-mail est invalide"],
    "age":   ["L'âge minimum est de 18 ans"]
  }
}
```

---

## REST API Reference

**Base URL:** `http://localhost:8081`  
**Locale:** `Accept-Language` header or `?lang=` query param

### Greeting Endpoints

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/greeting` | Simple "hello" in request locale |
| `GET` | `/api/greeting/welcome?name=Alice` | Personalized welcome |
| `GET` | `/api/greeting/time-of-day?name=Alice&hour=14` | Morning/afternoon/evening greeting |
| `GET` | `/api/greeting/all` | All greeting messages for the locale |

### Formatting Endpoints

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/formatting` | Currency, number, date, percent + isRtl for locale |
| `GET` | `/api/formatting/currency?amount=999.99` | Single currency format |

### Product Endpoints

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/products` | Product list with localized messages |
| `POST` | `/api/products` | Create product — localized validation errors |

### User Endpoints

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/users` | Create user — localized Bean Validation errors |

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+

### Run

```bash
cd 18-spring-i18n-rest-api
./mvnw spring-boot:run
```

Application starts on `http://localhost:8081`.

### Test All Locales

```bash
# English (default)
curl "http://localhost:8081/api/greeting/welcome?name=Alice"

# French via query param
curl "http://localhost:8081/api/greeting/welcome?name=Alice&lang=fr"

# German via Accept-Language header
curl "http://localhost:8081/api/greeting/welcome?name=Alice" \
  -H "Accept-Language: de"

# Arabic formatting (RTL)
curl "http://localhost:8081/api/formatting?lang=ar"

# Spanish validation errors
curl -X POST http://localhost:8081/api/users \
  -H "Content-Type: application/json" \
  -H "Accept-Language: es" \
  -d '{"name":"","email":"bad","age":5}'

# All greetings for French locale
curl "http://localhost:8081/api/greeting/all?lang=fr"
```

---

## Frontend Integration Example

**React hook for locale-aware API calls:**
```javascript
// hooks/useI18nApi.js
const useI18nApi = (locale = 'en') => {
    const fetchWithLocale = async (url, options = {}) => {
        const response = await fetch(`http://localhost:8081${url}`, {
            ...options,
            headers: {
                'Content-Type': 'application/json',
                'Accept-Language': locale,
                ...(options.headers || {})
            },
            credentials: 'include'
        });
        return response.json();
    };
    return { fetchWithLocale };
};

// Usage
const { fetchWithLocale } = useI18nApi('fr');
const result = await fetchWithLocale('/api/greeting/welcome?name=Alice');
console.log(result.data.message);  // "Bienvenue, Alice !"
console.log(result.locale);        // "fr"
```

---

## Configuration Reference

```yaml
server:
  port: 8081

spring:
  messages:
    basename: messages/messages
    encoding: UTF-8
    fallback-to-system-locale: false

i18n:
  default-locale: en
  supported-locales: en,fr,de,es,ar
  resolver-type: accept-header     # accept-header is best for REST APIs
  cookie:
    name: APP_LOCALE
    max-age: 31536000
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| `Accept-Language` header | `I18nConfig.java` | Standard HTTP header for language negotiation — stateless, RESTful; client sends `Accept-Language: fr` |
| `?lang=` override | `I18nConfig.java` | Custom resolver checks `?lang=` param first; useful for frontend testing without header manipulation |
| `ApiResponse` envelope | `ApiResponse.java` | Always include `locale` field in REST response — frontend can confirm which language was applied |
| `Content-Language` header | `CorsConfig.java` | Expose `Content-Language` via CORS so JavaScript can read the resolved locale from the response |
| CORS for frontend | `CorsConfig.java` | `CorsFilter` with `setAllowedOrigins` + `setAllowCredentials(true)` for Vite dev server |
| `MessageService` | `MessageService.java` | Wrap `MessageSource` — catch `NoSuchMessageException` and return key as fallback, never crash API |
| Localized validation | `UserDto.java` + `GlobalExceptionHandler.java` | `{bundle.key}` in `@NotBlank(message)` — Bean Validation uses `MessageSource` via `LocalValidatorFactoryBean` |
| RTL field in JSON | `FormattingResponse.java` | `isRtl: true` signals the frontend to apply RTL CSS — separation of concerns vs `dir="rtl"` in HTML |
| `FormattingService` | `FormattingService.java` | `NumberFormat.getCurrencyInstance(locale)` + `DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)` |
| Stateless locale | `application.yml` | `resolver-type: accept-header` — no cookie/session needed; each request carries its own locale |
