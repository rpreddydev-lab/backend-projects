# 17 — Spring i18n Masterclass

## What Is This Project?

A **comprehensive Spring Boot internationalization (i18n) reference** built on Spring MVC
and Thymeleaf that demonstrates locale resolution, message bundles, locale-aware formatting,
RTL (right-to-left) support, and wiring validation messages to the MessageSource.

Supported locales: **English (en), French (fr), German (de), Spanish (es), Arabic (ar)**.

---

## Why Does It Exist?

| Problem | Solution |
|---|---|
| "How do I serve the same page in multiple languages?" | `MessageSource` + message bundles (`messages_fr.properties`, etc.) loaded by `ReloadableResourceBundleMessageSource` |
| "How does the app know which language the user wants?" | `LocaleResolver` — three strategies: `Accept-Language` header, cookie, or session |
| "How do I change language without a full page reload?" | `?lang=fr` query parameter + `LocaleChangeInterceptor` — one click switches locale for all resolver types |
| "Currency formatting for €1.234.567,89 vs $1,234,567.89 vs ١٬٢٣٤٬٥٦٧٫٨٩ ر.س" | `NumberFormat.getCurrencyInstance(locale)` — locale-aware currency, number, date, and percentage formatting |
| "Arabic text should go right-to-left" | RTL detection via language tag; Thymeleaf template adds `dir="rtl"` attribute conditionally |
| "Validation error messages should also be localized" | `LocalValidatorFactoryBean.setValidationMessageSource()` — Bean Validation uses the app's `MessageSource` |

---

## How Is It Implemented?

```
HTTP Request
│  Accept-Language: fr  (or ?lang=fr)
▼
┌───────────────────────────────┐
│  LocaleChangeInterceptor      │
│  reads ?lang= param           │
│  calls LocaleResolver.setLocale│
└───────────────┬───────────────┘
                │
                ▼
┌──────────────────────────────────────┐
│  LocaleResolver (one of three)       │
│  accept-header: reads Accept-Language│
│  cookie:        APP_LOCALE cookie    │
│  session:       HttpSession locale   │
└───────────────┬──────────────────────┘
                │  Locale = fr_FR
                ▼
┌──────────────────────────────────────┐
│  Controller                          │
│  @RequestMapping("/greeting")        │
│  Locale locale injected as param     │
└───────────────┬──────────────────────┘
                │
                ▼
┌──────────────────────────────────────┐
│  MessageSource                       │
│  getMessage("greeting.hello", locale)│
│  → looks up messages_fr.properties  │
│  → "Bonjour"                         │
└───────────────┬──────────────────────┘
                │
                ▼
┌──────────────────────────────────────┐
│  Thymeleaf Template                  │
│  th:text="#{greeting.hello}"         │
│  th:attr="dir=${isRtl ? 'rtl' : ''}" │
└──────────────────────────────────────┘
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Message Bundles](#message-bundles)
4. [Core Concepts](#core-concepts)
   - [MessageSource Configuration](#1-messagesource-configuration)
   - [LocaleResolver — Three Strategies](#2-localeresolver--three-strategies)
   - [LocaleChangeInterceptor — ?lang= param](#3-localechangeinterceptor--lang-param)
   - [Locale in Controllers](#4-locale-in-controllers)
   - [Thymeleaf i18n — `#{}` Syntax](#5-thymeleaf-i18n---syntax)
   - [Locale-Aware Formatting](#6-locale-aware-formatting)
   - [RTL Support](#7-rtl-support)
   - [Localized Validation Messages](#8-localized-validation-messages)
   - [MessageFormat Placeholders](#9-messageformat-placeholders)
5. [REST API Reference](#rest-api-reference)
6. [Running the Application](#running-the-application)
7. [Configuration Reference](#configuration-reference)
8. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| spring-boot-starter-web | 3.2.3 | MVC, `HandlerInterceptor`, `LocaleResolver` |
| spring-boot-starter-thymeleaf | 3.2.3 | Server-side templating with `#{}` i18n syntax |
| spring-boot-starter-validation | 3.2.3 | Bean Validation wired to `MessageSource` |
| Java | 21 | `NumberFormat`, `DateTimeFormatter.ofLocalizedDate()` |

---

## Project Structure

```
17-spring-i18n-masterclass/
└── src/main/
    ├── java/com/i18n/
    │   ├── config/
    │   │   ├── I18nConfig.java          # MessageSource, LocaleResolver, LocaleChangeInterceptor
    │   │   └── I18nProperties.java      # @ConfigurationProperties for i18n.* settings
    │   ├── controller/
    │   │   ├── GreetingController.java  # Demo: locale-aware greeting page
    │   │   ├── ProductController.java   # Demo: localized product messages
    │   │   ├── FormattingController.java# Demo: currency/date/number formatting
    │   │   ├── UserController.java      # Demo: localized validation errors
    │   │   └── PageController.java      # Thymeleaf page rendering
    │   ├── service/
    │   │   ├── MessageService.java      # Wrapper around MessageSource
    │   │   └── FormattingService.java   # Locale-aware formatting via java.text
    │   ├── dto/
    │   │   ├── FormattingResponse.java  # currency, number, date, percent, isRtl
    │   │   ├── ApiResponse.java         # locale-aware API wrapper
    │   │   └── UserDto.java             # Validated DTO with i18n constraint messages
    │   └── exception/
    │       └── GlobalExceptionHandler.java  # Returns localized validation errors
    └── resources/
        ├── messages/
        │   ├── messages.properties      # Default (fallback) bundle
        │   ├── messages_en.properties   # English
        │   ├── messages_fr.properties   # French
        │   ├── messages_de.properties   # German
        │   ├── messages_es.properties   # Spanish
        │   └── messages_ar.properties   # Arabic (RTL)
        ├── templates/
        │   ├── index.html               # Home page — language switcher
        │   ├── greeting.html            # Greeting page — #{} interpolation
        │   └── formatting.html          # Formatting showcase
        └── application.yml              # port 8080; i18n.resolver-type=accept-header
```

---

## Message Bundles

Bundle files live in `classpath:/messages/` and are named `messages_{locale}.properties`.
The default bundle (`messages.properties` or `messages_en.properties`) is used as a fallback
when a key is missing from a specific locale.

```properties
# messages_en.properties
greeting.hello=Hello
greeting.welcome=Welcome, {0}!
greeting.goodbye=Goodbye, {0}!
product.created=Product "{0}" has been created successfully.
validation.name.blank=Name must not be blank
validation.price.positive=Price must be greater than 0

# messages_fr.properties
greeting.hello=Bonjour
greeting.welcome=Bienvenue, {0} !
greeting.goodbye=Au revoir, {0} !
product.created=Le produit "{0}" a été créé avec succès.
validation.name.blank=Le nom ne doit pas être vide
validation.price.positive=Le prix doit être supérieur à 0

# messages_de.properties
greeting.hello=Hallo
greeting.welcome=Willkommen, {0}!
greeting.goodbye=Auf Wiedersehen, {0}!

# messages_es.properties
greeting.hello=Hola
greeting.welcome=Bienvenido, {0}!

# messages_ar.properties (Arabic — RTL)
greeting.hello=مرحباً
greeting.welcome=أهلاً وسهلاً، {0}!
app.name=Spring i18n دورة متقدمة
```

**`{0}` placeholders** are `MessageFormat` positional args — filled in at runtime:
```java
messageSource.getMessage("greeting.welcome", new Object[]{"Alice"}, locale)
// → "Welcome, Alice!" (en)  or  "Bienvenue, Alice !" (fr)
```

---

## Core Concepts

### 1. MessageSource Configuration

```java
@Bean
public MessageSource messageSource() {
    ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
    source.setBasename("classpath:/messages/messages");   // loads messages.properties, messages_fr.properties, etc.
    source.setDefaultEncoding("UTF-8");
    source.setDefaultLocale(Locale.ENGLISH);              // fallback when specific bundle missing
    source.setFallbackToSystemLocale(false);              // don't fall back to OS locale
    source.setCacheSeconds(3600);                          // reload every hour (hot reload in dev)
    source.setAlwaysUseMessageFormat(true);               // always apply MessageFormat even without args
    return source;
}
```

**`ReloadableResourceBundleMessageSource` vs `ResourceBundleMessageSource`:**
- `ResourceBundleMessageSource` — loads bundles once at startup; fast; but changes require restart
- `ReloadableResourceBundleMessageSource` — can reload from disk; set `setCacheSeconds(-1)` for
  no cache during development

---

### 2. LocaleResolver — Three Strategies

The `LocaleResolver` determines the locale for each request. Three implementations are
provided, switchable via `i18n.resolver-type` in `application.yml`.

**Accept-Header (default) with `?lang=` override:**
```java
private LocaleResolver buildParamAwareAcceptHeaderLocaleResolver(
        Locale defaultLocale, List<Locale> supported) {

    return new AcceptHeaderLocaleResolver() {
        @Override
        public Locale resolveLocale(HttpServletRequest request) {
            String lang = request.getParameter("lang");  // check ?lang= param first
            if (StringUtils.hasText(lang)) {
                Locale requested = Locale.forLanguageTag(lang);
                return supported.contains(requested) ? requested : defaultLocale;
            }
            return super.resolveLocale(request);  // fall back to Accept-Language header
        }
        @Override
        public void setLocale(HttpServletRequest req, HttpServletResponse resp, Locale locale) {
            // no-op — Accept-Header resolver doesn't persist locale
        }
    };
}
```

**Cookie resolver** — persists locale in a browser cookie:
```java
private LocaleResolver buildCookieLocaleResolver(Locale defaultLocale) {
    CookieLocaleResolver resolver = new CookieLocaleResolver("APP_LOCALE");
    resolver.setDefaultLocale(defaultLocale);
    resolver.setCookieMaxAge(Duration.ofSeconds(31_536_000));  // 1 year
    resolver.setCookieHttpOnly(true);
    return resolver;
}
```

**Session resolver** — persists locale in HTTP session:
```java
private LocaleResolver buildSessionLocaleResolver(Locale defaultLocale) {
    SessionLocaleResolver resolver = new SessionLocaleResolver();
    resolver.setDefaultLocale(defaultLocale);
    return resolver;
}
```

**Comparison:**

| Strategy | Persistence | Suitable For |
|---|---|---|
| `accept-header` | None — read from header each request | Stateless APIs; `?lang=` override |
| `cookie` | Browser cookie (1 year default) | Web apps where user picks language once |
| `session` | HTTP session (until session expires) | Server-side web apps with sessions |

---

### 3. LocaleChangeInterceptor — `?lang=` param

The `LocaleChangeInterceptor` intercepts every request and calls `localeResolver.setLocale()`
when a `?lang=` param is present. This is how a "Select Language" button works.

```java
@Bean
public LocaleChangeInterceptor localeChangeInterceptor() {
    LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
    interceptor.setParamName("lang");  // responds to ?lang=fr, ?lang=de, etc.
    return interceptor;
}

@Override
public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(localeChangeInterceptor());  // applies to all requests
}
```

Usage: `GET /greeting?lang=fr` — switches to French for cookie/session resolvers.

---

### 4. Locale in Controllers

Spring MVC automatically injects the resolved `Locale` (and `MessageSource`) into controller
methods:

```java
@RestController
@RequestMapping("/api/greetings")
public class GreetingController {

    private final MessageSource messageSource;

    @GetMapping
    public Map<String, String> greet(@RequestParam(defaultValue = "World") String name,
                                     Locale locale) {
        // locale is automatically resolved by the LocaleResolver
        return Map.of(
            "hello",   messageSource.getMessage("greeting.hello", null, locale),
            "welcome", messageSource.getMessage("greeting.welcome", new Object[]{name}, locale),
            "goodbye", messageSource.getMessage("greeting.goodbye", new Object[]{name}, locale)
        );
    }
}
```

**Request → Response (locale=fr):**
```json
GET /api/greetings?name=Alice&lang=fr
{
  "hello": "Bonjour",
  "welcome": "Bienvenue, Alice !",
  "goodbye": "Au revoir, Alice !"
}
```

---

### 5. Thymeleaf i18n — `#{}` Syntax

Thymeleaf resolves `#{key}` expressions against the current `MessageSource` + `Locale`:

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org"
      th:lang="${#locale.language}"
      th:dir="${isRtl} ? 'rtl' : 'ltr'">
<head>
    <title th:text="#{greeting.pageTitle}">Greeting Page</title>
</head>
<body>
    <!-- Simple key lookup -->
    <h1 th:text="#{greeting.hello}">Hello</h1>

    <!-- Key with {0} placeholder — th:text concatenates args as array -->
    <p th:text="#{greeting.welcome(${userName})}">Welcome, User!</p>

    <!-- Conditional RTL styling -->
    <div th:class="${isRtl} ? 'text-right rtl-layout' : 'text-left'">
        <p th:text="#{home.description}">Description</p>
    </div>

    <!-- Language switcher — uses LocaleChangeInterceptor -->
    <a th:href="@{''(lang='en')}">English</a>
    <a th:href="@{''(lang='fr')}">Français</a>
    <a th:href="@{''(lang='de')}">Deutsch</a>
    <a th:href="@{''(lang='es')}">Español</a>
    <a th:href="@{''(lang='ar')}">العربية</a>
</body>
</html>
```

---

### 6. Locale-Aware Formatting

Java's `NumberFormat` and `DateTimeFormatter` produce locale-specific output for
currencies, numbers, dates, and percentages:

```java
@Service
public class FormattingService {

    private static final BigDecimal SAMPLE_CURRENCY = new BigDecimal("1234567.89");

    public FormattingResponse format(Locale locale) {
        return new FormattingResponse(
            locale.getDisplayName(locale),          // "English (United States)" or "Français (France)"
            locale.toLanguageTag(),                 // "en-US", "fr-FR", "ar"
            formatCurrency(locale),                 // "$1,234,567.89"  or "1 234 567,89 €"
            formatNumber(locale),                   // "9,876,543.21"   or "9 876 543,21"
            formatDate(locale),                     // "March 12, 2026" or "12 mars 2026"
            formatPercent(locale),                  // "75%"            or "75 %"
            isRtl(locale)                           // false for en/fr; true for ar
        );
    }

    private String formatCurrency(Locale locale) {
        return NumberFormat.getCurrencyInstance(locale).format(SAMPLE_CURRENCY);
    }

    private String formatNumber(Locale locale) {
        return NumberFormat.getNumberInstance(locale).format(new BigDecimal("9876543.21"));
    }

    private String formatDate(Locale locale) {
        return LocalDate.of(2026, 3, 12)
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale));
    }

    private String formatPercent(Locale locale) {
        return NumberFormat.getPercentInstance(locale).format(0.755);
    }

    private boolean isRtl(Locale locale) {
        return Set.of("ar", "he", "fa", "ur").contains(locale.getLanguage());
    }
}
```

**Formatting output comparison:**

| Locale | Currency | Date | Number |
|---|---|---|---|
| `en-US` | `$1,234,567.89` | `March 12, 2026` | `9,876,543.21` |
| `fr-FR` | `1 234 567,89 €` | `12 mars 2026` | `9 876 543,21` |
| `de-DE` | `1.234.567,89 €` | `12. März 2026` | `9.876.543,21` |
| `es-ES` | `1.234.567,89 €` | `12 de marzo de 2026` | `9.876.543,21` |
| `ar-SA` | `١٬٢٣٤٬٥٦٧٫٨٩ ر.س.‏` | `١٢ مارس ٢٠٢٦` | `٩٬٨٧٦٬٥٤٣٫٢١` |

---

### 7. RTL Support

Arabic, Hebrew, Farsi, and Urdu are right-to-left languages. The `FormattingService`
detects RTL and the Thymeleaf template applies `dir="rtl"` conditionally:

```java
private static final Set<String> RTL_LANGUAGES = Set.of("ar", "he", "fa", "ur");

private boolean isRtl(Locale locale) {
    return RTL_LANGUAGES.contains(locale.getLanguage());
}
```

```html
<!-- Apply RTL direction to the whole page when locale is Arabic -->
<html th:lang="${#locale.language}"
      th:dir="${isRtl} ? 'rtl' : 'ltr'">

<!-- Or per-element: -->
<div th:attr="dir=${isRtl} ? 'rtl' : 'ltr'">
    <p th:text="#{greeting.welcome(${name})}"></p>
</div>
```

**CSS RTL considerations:**
```css
/* Apply when dir="rtl" is set on a parent element */
[dir="rtl"] .text-left { text-align: right; }
[dir="rtl"] .float-left { float: right; }
[dir="rtl"] .margin-left { margin-right: var(--spacing); margin-left: 0; }
```

---

### 8. Localized Validation Messages

Wiring `LocalValidatorFactoryBean` to the app's `MessageSource` makes Bean Validation
constraint messages use the same message bundles as the rest of the app:

```java
// I18nConfig.java
@Override
public Validator getValidator() {
    LocalValidatorFactoryBean factory = new LocalValidatorFactoryBean();
    factory.setValidationMessageSource(messageSource());  // use app's MessageSource
    return factory;
}
```

```java
// UserDto.java — reference bundle keys in constraint messages
public record UserDto(
    @NotBlank(message = "{validation.name.blank}")
    String name,

    @Email(message = "{validation.email.invalid}")
    String email,

    @Positive(message = "{validation.price.positive}")
    Double price
) {}
```

```properties
# messages_fr.properties
validation.name.blank=Le nom ne doit pas être vide
validation.email.invalid=L'adresse e-mail est invalide
validation.price.positive=Le prix doit être supérieur à 0
```

**Controller:**
```java
@PostMapping("/api/users")
public UserDto createUser(@Valid @RequestBody UserDto user, Locale locale) {
    return userService.create(user);
}

// GlobalExceptionHandler — returns localized validation errors
@ExceptionHandler(MethodArgumentNotValidException.class)
public Map<String, List<String>> handleValidation(MethodArgumentNotValidException ex) {
    List<String> errors = ex.getBindingResult().getFieldErrors().stream()
            .map(FieldError::getDefaultMessage)   // already localized via MessageSource
            .collect(Collectors.toList());
    return Map.of("errors", errors);
}
```

---

### 9. MessageFormat Placeholders

Spring's `MessageSource` uses `java.text.MessageFormat` syntax for substitution:

```properties
# Positional args: {0}, {1}, ...
greeting.welcome=Welcome, {0}!
order.summary=Order {0} for {1,number,currency} placed on {2,date,long}

# Number formatting in message
stats.count=Found {0,number,integer} results
stats.rate=Processing at {0,number,percent} success rate
```

**Java:**
```java
messageSource.getMessage("order.summary",
    new Object[]{"ORD-001", new BigDecimal("49.99"), new Date()},
    locale);
// en → "Order ORD-001 for $49.99 placed on March 12, 2026"
// fr → "Order ORD-001 for 49,99 € placed on 12 mars 2026"
```

---

## REST API Reference

| Endpoint | Description | Example |
|---|---|---|
| `GET /api/greetings?name=Alice&lang=fr` | Localized greeting | `{"hello":"Bonjour","welcome":"Bienvenue, Alice !"}` |
| `GET /api/formatting?lang=de` | Locale-aware formatting showcase | currency, date, number, isRtl |
| `GET /api/products?lang=es` | Product listing with localized messages | |
| `POST /api/users` | Create user — validation messages in request locale | |
| `GET /` | Thymeleaf home page (Locale selector) | Browser |
| `GET /greeting` | Thymeleaf greeting page | Browser |
| `GET /formatting` | Formatting showcase page | Browser |

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+

### Run

```bash
cd 17-spring-i18n-masterclass
./mvnw spring-boot:run
```

Application starts on `http://localhost:8080`.

### Test i18n

```bash
# English (default)
curl http://localhost:8080/api/greetings?name=Alice
# {"hello":"Hello","welcome":"Welcome, Alice!"}

# French via query param
curl "http://localhost:8080/api/greetings?name=Alice&lang=fr"
# {"hello":"Bonjour","welcome":"Bienvenue, Alice !"}

# Arabic via Accept-Language header
curl http://localhost:8080/api/greetings?name=Alice \
  -H "Accept-Language: ar"
# {"hello":"مرحباً","welcome":"أهلاً وسهلاً، Alice!"}

# Formatting showcase for German
curl "http://localhost:8080/api/formatting?lang=de"
# {"currency":"1.234.567,89 €","date":"12. März 2026","isRtl":false}

# Open Thymeleaf home page in browser
open http://localhost:8080/
```

---

## Configuration Reference

```yaml
server:
  port: 8080

spring:
  messages:
    basename: messages/messages       # loads messages.properties, messages_fr.properties, etc.
    encoding: UTF-8
    fallback-to-system-locale: false

i18n:
  default-locale: en
  supported-locales: en,fr,de,es,ar
  resolver-type: accept-header        # accept-header | cookie | session
  cookie:
    name: APP_LOCALE
    max-age: 31536000                 # 1 year
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| `MessageSource` | `I18nConfig.java` | `ReloadableResourceBundleMessageSource` hot-reloads bundles; set `setFallbackToSystemLocale(false)` to prevent surprises |
| Bundle resolution | `messages/` folder | `messages_{locale}.properties` → specific; `messages.properties` → fallback; missing key → NoSuchMessageException if no default |
| `LocaleResolver` | `I18nConfig.java` | Three strategies: accept-header, cookie, session — switchable via `i18n.resolver-type` config |
| `LocaleChangeInterceptor` | `I18nConfig.java` | Intercepts `?lang=fr` on any request; calls `localeResolver.setLocale()` — for cookie/session this persists the change |
| Accept-Language override | `I18nConfig.java` | Custom `AcceptHeaderLocaleResolver` subclass reads `?lang=` param first; `setLocale()` is no-op (stateless) |
| Locale injection | `GreetingController.java` | Declare `Locale locale` as method param — Spring injects the resolved locale automatically |
| `MessageFormat` placeholders | `messages_en.properties` | `{0}`, `{1}` positional args; `{0,number,currency}` for locale-formatted values within the message |
| `NumberFormat` | `FormattingService.java` | `getCurrencyInstance(locale)`, `getNumberInstance(locale)`, `getPercentInstance(locale)` — all locale-aware |
| `DateTimeFormatter` | `FormattingService.java` | `ofLocalizedDate(FormatStyle.LONG).withLocale(locale)` — locale-specific date patterns |
| RTL detection | `FormattingService.java` | Check `locale.getLanguage()` against `{ar, he, fa, ur}`; set `dir="rtl"` in HTML |
| Thymeleaf `#{}` | `greeting.html` | `#{key}` resolves from `MessageSource` at render time using the current locale |
| Localized validation | `I18nConfig.java` | `LocalValidatorFactoryBean.setValidationMessageSource()` + `{validation.key}` in `@NotBlank` message |
