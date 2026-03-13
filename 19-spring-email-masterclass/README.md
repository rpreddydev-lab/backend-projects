# 19 — Spring Email Masterclass

## What Is This Project?

A **comprehensive Spring Boot email reference** that covers every aspect of sending email
from a production application — plain text, HTML, templates, attachments, inline images,
bulk sending, async delivery, retry on failure, and email audit records.

Uses **MailHog** for local SMTP development (catches all outgoing email for inspection).

---

## Why Does It Exist?

| Problem | Solution |
|---|---|
| "I need to send a welcome email when users register" | Thymeleaf HTML template → `EmailTemplateService.render()` → `JavaMailSender` |
| "My email endpoint blocks the HTTP thread for 300ms while SMTP handshake happens" | `AsyncEmailService` — `@Async("emailTaskExecutor")` delegates to a thread pool |
| "SMTP server is flaky — emails drop silently" | `@Retryable(retryFor = MailException.class, maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))` |
| "I have no idea if emails were delivered" | `EmailRecord` — every email is persisted as PENDING, then updated to SENT or FAILED |
| "How do I embed a logo in the email body?" | `MimeMessageHelper.addInline("logo", resource, "image/png")` + `<img src="cid:logo">` in HTML |
| "How do I test emails without hitting a real SMTP server?" | GreenMail (JUnit 5 extension) — in-process SMTP server that captures all messages |

---

## How Is It Implemented?

```
HTTP Request
│  POST /api/email/template
▼
┌──────────────────────────────────────┐
│  EmailController                     │
│  POST /api/email/simple              │
│  POST /api/email/template            │
│  POST /api/email/async/template      │
│  POST /api/email/attachment          │
│  POST /api/email/bulk                │
└───────────────┬──────────────────────┘
                │
       ┌────────┴────────┐
       │                 │
       ▼                 ▼
┌────────────┐  ┌──────────────────────┐
│ EmailService│  │ AsyncEmailService    │
│ (sync)     │  │ @Async thread pool   │
│ @Retryable │  │ CompletableFuture<T> │
└─────┬──────┘  └──────────┬───────────┘
      │                    │
      ▼                    ▼
┌─────────────────────────────────────┐
│  EmailBuilder                       │
│  buildPlainText()                   │
│  buildHtml()                        │
│  buildWithAttachments()             │
│  buildWithInlineImages()            │
│  → MimeMessageHelper                │
└──────────────┬──────────────────────┘
               │
               ▼
┌──────────────────────────────────────┐
│  EmailTemplateService                │
│  Thymeleaf TemplateEngine.process()  │
│  "email/welcome.html" → HTML string  │
└──────────────┬───────────────────────┘
               │
               ▼
┌──────────────────────────────────────┐
│  JavaMailSender.send(MimeMessage)    │
│  → MailHog (dev) / SMTP (prod)      │
└──────────────┬───────────────────────┘
               │
               ▼
┌──────────────────────────────────────┐
│  EmailRecord (JPA entity)            │
│  status: PENDING → SENT / FAILED     │
│  Audit + retry tracking              │
└──────────────────────────────────────┘
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Email Templates](#email-templates)
4. [Core Concepts](#core-concepts)
   - [JavaMailSender + MimeMessageHelper](#1-javamailsender--mimemessagehelper)
   - [HTML Emails](#2-html-emails)
   - [Thymeleaf Email Templates](#3-thymeleaf-email-templates)
   - [Attachments](#4-attachments)
   - [Inline (Embedded) Images](#5-inline-embedded-images)
   - [Async Email Sending](#6-async-email-sending)
   - [@Retryable on MailException](#7-retryable-on-mailexception)
   - [Email Audit Records](#8-email-audit-records)
   - [Bulk Email](#9-bulk-email)
   - [Testing with GreenMail](#10-testing-with-greenmail)
5. [REST API Reference](#rest-api-reference)
6. [Running the Application](#running-the-application)
7. [Configuration Reference](#configuration-reference)
8. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| spring-boot-starter-mail | 3.2.3 | `JavaMailSender`, `MimeMessage`, SMTP configuration |
| spring-boot-starter-thymeleaf | 3.2.3 | HTML email template rendering |
| spring-retry | 2.0.x | `@Retryable` automatic retry on `MailException` |
| spring-aspects | — | AOP proxy required for `@Retryable` to work |
| spring-boot-starter-data-jpa | 3.2.3 | `EmailRecord` audit persistence |
| H2 / PostgreSQL | — | In-memory (dev) / PostgreSQL (prod) via Flyway |
| greenmail-junit5 | 2.1.x | In-process SMTP server for tests |
| Micrometer + Prometheus | 3.2.3 | `email.sent.total`, `email.failures.total`, `email.send.duration` |

---

## Project Structure

```
19-spring-email-masterclass/
└── src/
    ├── main/
    │   ├── java/com/emailmaster/
    │   │   ├── config/
    │   │   │   ├── AppConfig.java              # @EnableAsync, ThreadPoolTaskExecutor
    │   │   │   ├── EmailProperties.java         # @ConfigurationProperties email.*
    │   │   │   └── EmailHealthIndicator.java    # Custom HealthIndicator for SMTP
    │   │   ├── controller/
    │   │   │   ├── EmailController.java         # All send endpoints
    │   │   │   └── EmailAuditController.java    # GET /api/emails (audit log)
    │   │   ├── domain/
    │   │   │   ├── EmailRecord.java             # JPA entity: to/subject/status/attempts
    │   │   │   ├── EmailStatus.java             # PENDING, SENT, FAILED
    │   │   │   └── EmailType.java               # WELCOME, PASSWORD_RESET, ORDER_CONFIRMATION, NOTIFICATION, SIMPLE
    │   │   ├── dto/
    │   │   │   ├── SimpleEmailRequest.java      # to, subject, body, html, cc, bcc
    │   │   │   ├── TemplateEmailRequest.java    # templateName, variables map
    │   │   │   ├── BulkEmailRequest.java        # List<SimpleEmailRequest>
    │   │   │   ├── EmailResponse.java           # id, status, message
    │   │   │   └── EmailStatsDto.java           # total, sent, failed, pending counts
    │   │   ├── repository/
    │   │   │   └── EmailRecordRepository.java
    │   │   └── service/
    │   │       ├── EmailService.java            # Sync send + @Retryable + audit
    │   │       ├── EmailBuilder.java            # MimeMessage factory (all types)
    │   │       ├── EmailTemplateService.java    # Thymeleaf → HTML string
    │   │       ├── AsyncEmailService.java       # @Async wrappers → CompletableFuture
    │   │       └── ScheduledEmailService.java   # @Scheduled retry of FAILED emails
    │   └── resources/
    │       ├── templates/email/
    │       │   ├── welcome.html                 # Welcome email template
    │       │   ├── password-reset.html          # Password reset email
    │       │   ├── order-confirmation.html      # Order confirmation email
    │       │   └── notification.html            # Generic notification email
    │       └── application.yml
    └── test/
        └── java/com/emailmaster/
            └── EmailServiceGreenMailTest.java   # GreenMail in-process SMTP tests
```

---

## Email Templates

Templates live in `src/main/resources/templates/email/` and are rendered by Thymeleaf.
Each is a standalone HTML file (not inheriting from a layout) so email clients can render
them without CSS complexity.

### welcome.html

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<body>
  <h1 th:text="'Welcome, ' + ${name} + '!'">Welcome!</h1>
  <p>Your account has been created successfully.</p>
  <a th:href="${activationUrl}">Activate your account</a>
  <p>This link expires in <span th:text="${expiryHours}">24</span> hours.</p>
</body>
</html>
```

### password-reset.html

```html
<h2>Password Reset Request</h2>
<p>We received a request to reset your password.</p>
<a th:href="${resetUrl}">Reset Password</a>
<p>If you didn't request this, ignore this email.</p>
<p>Token expires at: <span th:text="${expiry}">10:00 AM</span></p>
```

---

## Core Concepts

### 1. JavaMailSender + MimeMessageHelper

`JavaMailSender` is the Spring abstraction over Jakarta Mail. `MimeMessageHelper` simplifies
`MimeMessage` construction:

```java
MimeMessage message = mailSender.createMimeMessage();

// multipart=true enables attachments + inline images
// Always use "UTF-8" for HTML content
MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

helper.setFrom("noreply@myapp.com", "My App");
helper.setTo("user@example.com");
helper.setCc(new String[]{"manager@example.com"});
helper.setBcc(new String[]{"audit@example.com"});
helper.setReplyTo("support@myapp.com");
helper.setSubject("Welcome to My App!");
helper.setText(htmlBody, true);  // true = HTML

mailSender.send(message);
```

---

### 2. HTML Emails

```java
// EmailBuilder.java
public MimeMessage buildHtml(String to, String subject, String htmlBody,
                              List<String> cc, List<String> bcc,
                              String replyTo) throws Exception {
    MimeMessage message = mailSender.createMimeMessage();
    MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
    // Set from, to, cc, bcc, replyTo, subject via helper
    applyHeaders(helper, to, cc, bcc, replyTo, subject);
    helper.setText(htmlBody, true);  // second arg = isHtml
    return message;
}
```

For HTML emails, always pass `multipart = true` to `MimeMessageHelper` — even if no
attachments — so the MIME structure is correct for HTML rendering.

---

### 3. Thymeleaf Email Templates

`EmailTemplateService` uses the Thymeleaf `TemplateEngine` to render `.html` templates
to a `String` that is then passed to `MimeMessageHelper.setText()`:

```java
@Service
public class EmailTemplateService {

    private final TemplateEngine templateEngine;

    public String render(String templateName, Map<String, Object> variables) {
        Context ctx = new Context(Locale.ENGLISH);
        if (variables != null) {
            ctx.setVariables(variables);  // injects variables into th:text, th:href etc.
        }
        // Resolves "email/welcome" → classpath:templates/email/welcome.html
        return templateEngine.process("email/" + templateName, ctx);
    }
}
```

**Sending a template email:**
```java
TemplateEmailRequest request = new TemplateEmailRequest(
    "user@example.com",
    "Welcome to the App!",
    "welcome",                         // → templates/email/welcome.html
    Map.of(
        "name", "Alice",
        "activationUrl", "https://app.example.com/activate?token=abc123",
        "expiryHours", 24
    ),
    EmailType.WELCOME,
    List.of(), List.of(),
    null, null
);
emailService.sendTemplate(request);
```

---

### 4. Attachments

```java
// Byte array attachments (e.g., generated PDFs, reports)
public MimeMessage buildWithAttachments(String to, String subject, String htmlBody,
                                         List<String> cc, List<String> bcc,
                                         String replyTo,
                                         Map<String, byte[]> attachments) throws Exception {
    MimeMessage message = mailSender.createMimeMessage();
    MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
    applyHeaders(helper, to, cc, bcc, replyTo, subject);
    helper.setText(htmlBody, true);

    for (Map.Entry<String, byte[]> entry : attachments.entrySet()) {
        helper.addAttachment(
            entry.getKey(),                      // filename: "invoice.pdf"
            new ByteArrayResource(entry.getValue())  // file bytes
        );
    }
    return message;
}

// MultipartFile attachments (from web upload)
public MimeMessage buildWithMultipartAttachments(
        String to, String subject, String htmlBody,
        List<MultipartFile> files) throws Exception {
    MimeMessage message = mailSender.createMimeMessage();
    MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
    // ...
    for (MultipartFile file : files) {
        helper.addAttachment(file.getOriginalFilename(),
                             new ByteArrayResource(file.getBytes()));
    }
    return message;
}
```

---

### 5. Inline (Embedded) Images

Inline images are embedded in the email body and referenced via `cid:` (Content-ID).
This ensures the logo appears even when the client blocks external images.

```java
public MimeMessage buildWithInlineImages(String to, String subject, String htmlBody,
                                          Map<String, String> inlineImages) throws Exception {
    MimeMessage message = mailSender.createMimeMessage();
    MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
    applyHeaders(helper, to, null, null, null, subject);
    helper.setText(htmlBody, true);

    for (Map.Entry<String, String> entry : inlineImages.entrySet()) {
        ClassPathResource resource = new ClassPathResource(entry.getValue());
        String contentType = resolveImageContentType(entry.getValue()); // "image/png"
        helper.addInline(entry.getKey(), resource, contentType);  // key = Content-ID
    }
    return message;
}
```

**HTML template references the image via `cid:`:**
```html
<!-- cid: + the key passed to addInline() -->
<img src="cid:logo" alt="Company Logo" width="150">
<img src="cid:banner" alt="Banner">
```

**Usage:**
```java
Map<String, String> images = Map.of(
    "logo",   "static/images/logo.png",    // classpath path
    "banner", "static/images/banner.jpg"
);
emailBuilder.buildWithInlineImages(to, subject, htmlBody, images);
```

---

### 6. Async Email Sending

`AsyncEmailService` wraps the synchronous `EmailService` with `@Async` so the HTTP response
returns immediately without waiting for SMTP:

```java
@Service
public class AsyncEmailService {

    private final EmailService emailService;

    @Async("emailTaskExecutor")   // runs on a dedicated thread pool
    public CompletableFuture<EmailResponse> sendSimpleAsync(SimpleEmailRequest req) {
        return CompletableFuture.completedFuture(emailService.sendSimple(req));
    }

    @Async("emailTaskExecutor")
    public CompletableFuture<EmailResponse> sendTemplateAsync(TemplateEmailRequest req) {
        return CompletableFuture.completedFuture(emailService.sendTemplate(req));
    }

    @Async("emailTaskExecutor")
    public CompletableFuture<List<EmailResponse>> sendBulkAsync(BulkEmailRequest req) {
        return CompletableFuture.completedFuture(emailService.sendBulk(req));
    }
}
```

**Thread pool configuration:**
```java
@EnableAsync
@Configuration
public class AppConfig {
    @Bean("emailTaskExecutor")
    public TaskExecutor emailTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("email-");
        executor.initialize();
        return executor;
    }
}
```

**`@Async` works only on Spring beans** — calling `sendTemplateAsync()` from within the
same bean (self-invocation) bypasses the AOP proxy and runs synchronously.

---

### 7. `@Retryable` on MailException

Transient SMTP failures (connection refused, timeout) are automatically retried:

```java
@Retryable(
    retryFor = org.springframework.mail.MailException.class,
    maxAttempts = 3,
    backoff = @Backoff(delay = 2000, multiplier = 2)  // 2s, 4s, 8s
)
public EmailResponse sendSimple(SimpleEmailRequest req) {
    // If MailException is thrown, Spring retries up to 3 times with exponential backoff
    // After 3 failures, throws the exception (which is caught and sets status=FAILED)
    ...
}
```

**Requirements:** `@EnableRetry` + `spring-aspects` on the classpath (for AOP proxy).

```java
@EnableAsync
@EnableRetry    // enables @Retryable processing
@Configuration
public class AppConfig { ... }
```

---

### 8. Email Audit Records

Every email send attempt is tracked in the `email_records` table:

```java
@Entity
@Table(name = "email_records")
public class EmailRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String toAddress;
    private String subject;
    @Enumerated(EnumType.STRING) private EmailStatus status;  // PENDING, SENT, FAILED
    @Enumerated(EnumType.STRING) private EmailType type;      // WELCOME, ORDER_CONFIRMATION, etc.
    private String templateName;
    private int attemptCount;
    private String errorMessage;
    private String correlationId;
    private Instant createdAt;
    private Instant sentAt;
    private boolean hasAttachment;
    private List<String> cc;
    private List<String> bcc;
}
```

**Lifecycle in `EmailService`:**
1. `initRecord(...)` — persists with `status = PENDING`
2. `mailSender.send(message)` — actually sends
3. `record.setStatus(EmailStatus.SENT)` — on success
4. On `MailException` after retries exhausted → `record.setStatus(EmailStatus.FAILED)`

**Scheduled retry of FAILED emails:**
```java
@Scheduled(fixedDelay = 300_000)  // every 5 minutes
public void retryFailedEmails() {
    List<EmailRecord> failed = repository.findByStatusAndAttemptCountLessThan(
            EmailStatus.FAILED, maxRetries);
    failed.forEach(record -> {
        // rebuild and retry
    });
}
```

---

### 9. Bulk Email

```java
public List<EmailResponse> sendBulk(BulkEmailRequest req) {
    return req.emails().stream()
            .map(this::sendSimple)   // sends each sequentially; use async variant for parallel
            .collect(Collectors.toList());
}
```

For high-volume bulk, use `sendBulkAsync()` which delegates to the thread pool, or integrate
a proper queue (Kafka, SQS) to decouple email sending from the web request lifecycle.

---

### 10. Testing with GreenMail

GreenMail starts an in-process SMTP server that captures all outgoing messages:

```java
@SpringBootTest
@TestPropertySource(properties = {
    "spring.mail.host=localhost",
    "spring.mail.port=3025"           // GreenMail's SMTP port
})
class EmailServiceGreenMailTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(
            ServerSetupTest.SMTP.port(3025));

    @Autowired
    EmailService emailService;

    @Test
    void sendSimple_deliversEmail() throws Exception {
        emailService.sendSimple(new SimpleEmailRequest(
                "user@example.com", "Test Subject",
                "Hello World", false, EmailType.SIMPLE,
                null, List.of(), List.of(), null));

        // Wait for async delivery if needed
        greenMail.waitForIncomingEmail(3000, 1);

        MimeMessage[] received = greenMail.getReceivedMessages();
        assertThat(received).hasSize(1);
        assertThat(received[0].getSubject()).isEqualTo("Test Subject");
        assertThat(received[0].getAllRecipients()[0].toString()).isEqualTo("user@example.com");
    }

    @Test
    void sendTemplate_rendersWelcomeHtml() throws Exception {
        emailService.sendTemplate(new TemplateEmailRequest(
                "new@example.com", "Welcome!",
                "welcome",
                Map.of("name", "Alice", "activationUrl", "https://app.example.com/activate",
                       "expiryHours", 24),
                EmailType.WELCOME, List.of(), List.of(), null, null));

        greenMail.waitForIncomingEmail(3000, 1);
        MimeMessage msg = greenMail.getReceivedMessages()[0];
        String body = GreenMailUtil.getBody(msg);
        assertThat(body).contains("Welcome, Alice!");
        assertThat(body).contains("https://app.example.com/activate");
    }
}
```

---

## REST API Reference

**Base URL:** `http://localhost:8080`

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/email/simple` | Send plain text or HTML email |
| `POST` | `/api/email/template` | Send templated HTML email |
| `POST` | `/api/email/async/template` | Async template email — returns 202 immediately |
| `POST` | `/api/email/attachment` | Send email with file attachments |
| `POST` | `/api/email/bulk` | Send multiple emails |
| `POST` | `/api/email/retry/{id}` | Retry a FAILED email by ID |
| `GET` | `/api/emails` | Paginated email audit log |
| `GET` | `/api/emails/{id}` | Get audit record by ID |
| `GET` | `/api/emails/stats` | Count by status |

### Example Requests

```bash
# Send simple HTML email
curl -X POST http://localhost:8080/api/email/simple \
  -H "Content-Type: application/json" \
  -d '{"to":"user@example.com","subject":"Hello","body":"<h1>Hi!</h1>","html":true}'

# Send template email
curl -X POST http://localhost:8080/api/email/template \
  -H "Content-Type: application/json" \
  -d '{
    "to": "alice@example.com",
    "subject": "Welcome!",
    "templateName": "welcome",
    "variables": {
      "name": "Alice",
      "activationUrl": "https://example.com/activate?token=xyz",
      "expiryHours": 24
    }
  }'

# Bulk send
curl -X POST http://localhost:8080/api/email/bulk \
  -H "Content-Type: application/json" \
  -d '{"emails":[
    {"to":"a@example.com","subject":"Hello","body":"Hi A","html":false},
    {"to":"b@example.com","subject":"Hello","body":"Hi B","html":false}
  ]}'

# View audit log
curl "http://localhost:8080/api/emails?page=0&size=20"

# Email stats
curl http://localhost:8080/api/emails/stats
```

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+
- MailHog (local SMTP catch-all)

### Start MailHog

```bash
# Docker
docker run -d -p 1025:1025 -p 8025:8025 mailhog/mailhog

# macOS Homebrew
brew install mailhog && mailhog
```

MailHog SMTP listens on port **1025**. Web UI at `http://localhost:8025`.

### Run the Application

```bash
cd 19-spring-email-masterclass
./mvnw spring-boot:run
```

Application starts on `http://localhost:8080`.

---

## Configuration Reference

```yaml
spring:
  mail:
    host: localhost
    port: 1025          # MailHog dev SMTP
    username:           # empty for MailHog
    password:
    properties:
      mail:
        smtp:
          auth: false
          starttls:
            enable: false
    default-encoding: UTF-8

# Production SMTP (Gmail example)
# spring.mail.host: smtp.gmail.com
# spring.mail.port: 587
# spring.mail.username: sender@gmail.com
# spring.mail.password: ${GMAIL_APP_PASSWORD}
# spring.mail.properties.mail.smtp.auth: true
# spring.mail.properties.mail.smtp.starttls.enable: true

email:
  default-from: noreply@example.com
  default-from-name: My App
  max-retry-attempts: 3
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| `JavaMailSender` | `EmailService.java` | Spring abstraction over Jakarta Mail; configured by `spring.mail.*` properties |
| `MimeMessageHelper` | `EmailBuilder.java` | Use `new MimeMessageHelper(msg, true, "UTF-8")` — `multipart=true` required for HTML + attachments |
| HTML email | `EmailBuilder.java` | `helper.setText(html, true)` — second arg is `isHtml`; always UTF-8 for international content |
| Thymeleaf templates | `EmailTemplateService.java` | `templateEngine.process("email/welcome", ctx)` renders `.html` → `String`; pass as `setText(html, true)` |
| Attachments | `EmailBuilder.java` | `helper.addAttachment("name.pdf", new ByteArrayResource(bytes))` |
| Inline images | `EmailBuilder.java` | `helper.addInline("logo", resource, "image/png")` + `<img src="cid:logo">` in HTML |
| `@Async` | `AsyncEmailService.java` | Named thread pool `emailTaskExecutor`; returns `CompletableFuture<T>`; HTTP responds before SMTP completes |
| `@Retryable` | `EmailService.java` | `retryFor = MailException.class, maxAttempts = 3, backoff = @Backoff(delay=2000, multiplier=2)` — exponential backoff |
| Audit record | `EmailRecord.java` | PENDING → SENT/FAILED; track attempts, error message, correlationId; enables retry and reporting |
| GreenMail testing | `EmailServiceGreenMailTest.java` | In-process SMTP; `greenMail.getReceivedMessages()` verifies delivery without real server |
| `MailHog` | `application.yml` | Local catch-all SMTP — web UI at port 8025 shows all sent emails; never leaks in dev |
| `@EnableRetry` | `AppConfig.java` | Required to activate `@Retryable`; `spring-aspects` must be on classpath for AOP proxy |
