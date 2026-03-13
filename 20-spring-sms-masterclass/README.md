# 20 — Spring SMS Masterclass

## What Is This Project?

A **comprehensive Spring Boot SMS reference** that covers SMS sending via multiple
provider backends (Twilio, AWS SNS, Mock), OTP generation and verification, bulk SMS,
async delivery, retry on failure, and SMS audit records.

Uses the **Strategy pattern** to swap providers via configuration — switch between
Twilio, AWS SNS, or a mock (for testing) with a single property change.

---

## Why Does It Exist?

| Problem | Solution |
|---|---|
| "I need to send OTPs for phone number verification" | `SmsService.sendOtp()` — generates code with `SecureRandom`, persists with expiry, sends via provider |
| "I want to switch between Twilio and AWS SNS without code changes" | `SmsSenderProvider` interface + `@ConditionalOnProperty("app.sms.provider")` — one config change swaps the entire SMS backend |
| "SMS API calls are slow — I don't want to block the HTTP thread" | `AsyncSmsService` — `@Async("smsTaskExecutor")` delegates to a thread pool |
| "The SMS provider is down intermittently" | `@Retryable(retryFor = SmsSendProviderException.class, maxAttempts = 3, backoff = @Backoff)` |
| "I need to track SMS delivery status" | `SmsRecord` JPA entity — PENDING → SENT → DELIVERED / FAILED |
| "How do I test without a real phone number or billing?" | `MockSmsProvider` — logs messages locally; active by default |

---

## How Is It Implemented?

```
HTTP Request
│  POST /api/sms/send  or  /api/sms/otp
▼
┌──────────────────────────────────────┐
│  SmsController                       │
└──────────────────┬───────────────────┘
                   │
          ┌────────┴────────┐
          │                 │
          ▼                 ▼
┌──────────────┐  ┌─────────────────────┐
│ SmsService   │  │ AsyncSmsService      │
│ (sync)       │  │ @Async thread pool  │
│ @Retryable   │  │ CompletableFuture   │
└──────┬───────┘  └─────────────────────┘
       │
       ▼
┌──────────────────────────────────────┐
│  SmsSenderProvider (interface)       │
│  ├─ TwilioSmsProvider                │ @ConditionalOnProperty(provider=TWILIO)
│  │   Twilio.Message.creator()       │
│  ├─ AwsSnsSmsProvider               │ @ConditionalOnProperty(provider=AWS_SNS)
│  │   SnsClient.publish()            │
│  └─ MockSmsProvider                 │ @ConditionalOnProperty(provider=MOCK) [default]
│      logs to console                │
└──────────────────────────────────────┘
       │
       ▼
┌──────────────────────────────────────┐
│  SmsRecord (JPA entity)              │
│  status: PENDING → SENT / FAILED    │
│  otpCode, otpExpiresAt (for OTP)    │
└──────────────────────────────────────┘
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [SmsSenderProvider Strategy Pattern](#1-smssenderprovider-strategy-pattern)
   - [TwilioSmsProvider](#2-twiliosmsprovider)
   - [AwsSnsSmsProvider](#3-awssnsssmsprovider)
   - [MockSmsProvider](#4-mocksmsprovider)
   - [OTP Generation and Verification](#5-otp-generation-and-verification)
   - [@Retryable on Provider Failure](#6-retryable-on-provider-failure)
   - [Async SMS Sending](#7-async-sms-sending)
   - [SMS Audit Records](#8-sms-audit-records)
   - [Bulk SMS](#9-bulk-sms)
   - [Custom HealthIndicator](#10-custom-healthindicator)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Configuration Reference](#configuration-reference)
7. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| twilio | 9.x | Twilio REST SDK — `Message.creator().create()` |
| aws-sdk-java / sns | 2.x | AWS SDK v2 — `SnsClient.publish()` for direct SMS |
| spring-retry | 2.0.x | `@Retryable` on provider failures |
| spring-aspects | — | AOP proxy required for `@Retryable` |
| spring-boot-starter-data-jpa | 3.2.3 | `SmsRecord` audit persistence |
| H2 / PostgreSQL | — | In-memory (dev) / PostgreSQL (prod) |
| Micrometer + Prometheus | 3.2.3 | `sms.sent.total`, `sms.failures.total`, `sms.send.duration` |
| Java | 21 | `SecureRandom` for OTP generation |

---

## Project Structure

```
20-spring-sms-masterclass/
└── src/main/java/com/smsmaster/
    ├── config/
    │   ├── AppConfig.java              # @EnableAsync, @EnableRetry, thread pool
    │   ├── SmsProperties.java          # @ConfigurationProperties app.sms.*
    │   └── SmsHealthIndicator.java     # HealthIndicator that checks provider.isHealthy()
    ├── controller/
    │   ├── SmsController.java          # /api/sms/* send endpoints
    │   └── SmsAuditController.java     # /api/sms/audit/* query endpoints
    ├── domain/
    │   ├── SmsRecord.java              # JPA entity: to/from/body/status/otpCode
    │   ├── SmsProvider.java            # Enum: TWILIO, AWS_SNS, MOCK
    │   ├── SmsStatus.java              # Enum: PENDING, SENT, DELIVERED, FAILED
    │   └── SmsType.java                # Enum: OTP, NOTIFICATION, MARKETING, TRANSACTIONAL
    ├── dto/
    │   ├── SendSmsRequest.java         # to, from, body, smsType, correlationId
    │   ├── BulkSmsRequest.java         # List<SendSmsRequest>
    │   ├── OtpRequest.java             # to, correlationId
    │   ├── OtpVerifyRequest.java       # to, code
    │   ├── OtpVerifyResponse.java      # valid: boolean
    │   ├── SmsResponse.java            # id, status, providerMessageId
    │   └── SmsStatsDto.java            # total, sent, failed, pending, delivered
    ├── provider/
    │   ├── SmsSenderProvider.java      # Strategy interface: send(), providerName(), isHealthy()
    │   ├── TwilioSmsProvider.java      # @ConditionalOnProperty(provider=TWILIO)
    │   ├── AwsSnsSmsProvider.java      # @ConditionalOnProperty(provider=AWS_SNS)
    │   ├── MockSmsProvider.java        # @ConditionalOnProperty(provider=MOCK) [default]
    │   └── SmsSendProviderException.java
    ├── repository/
    │   └── SmsRecordRepository.java
    └── service/
        ├── SmsService.java             # Core: sendSms, sendOtp, verifyOtp, sendBulk
        ├── AsyncSmsService.java        # @Async wrappers
        └── ScheduledSmsService.java    # @Scheduled retry of FAILED records
```

---

## Core Concepts

### 1. SmsSenderProvider Strategy Pattern

The `SmsSenderProvider` interface decouples the SMS sending logic from the provider
implementation. Exactly **one** implementation is active per deployment, controlled by
`app.sms.provider`:

```java
public interface SmsSenderProvider {
    String send(String to, String from, String body);
    SmsProvider providerName();
    boolean isHealthy();  // called by health indicator
}
```

Only one bean is loaded thanks to `@ConditionalOnProperty`:

```java
// TwilioSmsProvider — active when app.sms.provider=TWILIO
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "TWILIO")
public class TwilioSmsProvider implements SmsSenderProvider { ... }

// AwsSnsSmsProvider — active when app.sms.provider=AWS_SNS
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "AWS_SNS")
public class AwsSnsSmsProvider implements SmsSenderProvider { ... }

// MockSmsProvider — active when app.sms.provider=MOCK (default)
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "MOCK", matchIfMissing = true)
public class MockSmsProvider implements SmsSenderProvider { ... }
```

`SmsService` depends only on the interface — it never imports Twilio or AWS SDK classes:

```java
@Service
public class SmsService {
    private final SmsSenderProvider provider;  // injected — could be any implementation

    public SmsService(SmsSenderProvider provider, ...) {
        this.provider = provider;
    }

    public SmsResponse sendSms(SendSmsRequest req) {
        // Works regardless of which provider is active
        String messageId = provider.send(req.to(), req.from(), req.body());
        ...
    }
}
```

---

### 2. TwilioSmsProvider

Uses the Twilio Java SDK to send SMS via Twilio's REST API:

```java
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "TWILIO")
public class TwilioSmsProvider implements SmsSenderProvider {

    @PostConstruct
    void init() {
        // Initialize global Twilio client — must be done once per application
        Twilio.init(props.getTwilioAccountSid(), props.getTwilioAuthToken());
    }

    @Override
    public String send(String to, String from, String body) {
        String sender = (from != null && !from.isBlank()) ? from : props.getTwilioFromNumber();
        try {
            Message msg = Message.creator(
                    new PhoneNumber(to),      // to: "+14155551234"
                    new PhoneNumber(sender),  // from: "+15005550006" (Twilio test number)
                    body)
                .create();
            return msg.getSid();  // "SMxxxxxxxxxxxxxxxx" — Twilio message ID
        } catch (ApiException ex) {
            throw new SmsSendProviderException("Twilio API error: " + ex.getMessage(), ex);
        }
    }

    @Override
    public boolean isHealthy() {
        // Verify credentials by fetching account info
        Account.fetcher(props.getTwilioAccountSid()).fetch();
        return true;
    }
}
```

**Configuration:**
```yaml
app:
  sms:
    provider: TWILIO
    twilio-account-sid: ${TWILIO_ACCOUNT_SID}
    twilio-auth-token: ${TWILIO_AUTH_TOKEN}
    twilio-from-number: "+15005550006"  # Twilio test number (no charges)
```

---

### 3. AwsSnsSmsProvider

Uses AWS SDK v2's `SnsClient` to send direct SMS (or via a topic):

```java
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "AWS_SNS")
public class AwsSnsSmsProvider implements SmsSenderProvider {

    private SnsClient snsClient;

    @PostConstruct
    void init() {
        snsClient = SnsClient.builder()
            .region(Region.of(props.getAwsRegion()))
            .credentialsProvider(StaticCredentialsProvider.create(
                AwsBasicCredentials.create(props.getAwsAccessKey(), props.getAwsSecretKey())))
            .build();
    }

    @PreDestroy
    void shutdown() { snsClient.close(); }

    @Override
    public String send(String to, String from, String body) {
        PublishRequest.Builder req = PublishRequest.builder().message(body);

        if (props.getAwsSnsTopicArn() != null && !props.getAwsSnsTopicArn().isBlank()) {
            req.topicArn(props.getAwsSnsTopicArn());  // fan-out via SNS topic
        } else {
            req.phoneNumber(to);   // direct SMS to phone number
        }

        PublishResponse response = snsClient.publish(req.build());
        return response.messageId();
    }

    @Override
    public boolean isHealthy() {
        snsClient.listTopics();  // lightweight probe
        return true;
    }
}
```

**AWS SNS Direct SMS notes:**
- Phone numbers must be in E.164 format: `+14155551234`
- AWS SNS charges per SMS — use sandbox mode for testing
- Supported in regions: `us-east-1`, `eu-west-1`, etc.
- Set `DefaultSMSType: Transactional` for OTPs (higher delivery priority vs `Promotional`)

---

### 4. MockSmsProvider

Used in development and tests — logs the message instead of sending:

```java
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "MOCK", matchIfMissing = true)
public class MockSmsProvider implements SmsSenderProvider {

    private static final Logger log = LoggerFactory.getLogger(MockSmsProvider.class);

    @Override
    public String send(String to, String from, String body) {
        String messageId = "MOCK-" + UUID.randomUUID();
        log.info("📱 MOCK SMS → to={} from={} body={} id={}", to, from, body, messageId);
        return messageId;
    }

    @Override
    public SmsProvider providerName() { return SmsProvider.MOCK; }

    @Override
    public boolean isHealthy() { return true; }
}
```

---

### 5. OTP Generation and Verification

Secure OTP (One-Time Password) workflow:

```java
// Generate and send OTP
public SmsResponse sendOtp(OtpRequest req) {
    // Cryptographically secure random number
    String code = generateOtpCode(props.getOtpLength());  // e.g., "847293"

    String body = "Your verification code is: " + code
                + ". Expires in " + props.getOtpExpiryMinutes() + " minutes.";

    SmsRecord record = initRecord(req.to(), null, body, SmsType.OTP, req.correlationId());
    record.setOtpCode(code);
    record.setOtpExpiresAt(Instant.now().plusSeconds(props.getOtpExpiryMinutes() * 60L));
    repository.save(record);

    return doSend(record, null);
}

// Verify OTP
@Transactional
public boolean verifyOtp(OtpVerifyRequest req) {
    // Find active (SENT, not expired) OTP records for this phone number
    List<SmsRecord> active = repository.findActiveOtp(req.to(), Instant.now());
    for (SmsRecord r : active) {
        if (req.code().equals(r.getOtpCode())) {
            r.setStatus(SmsStatus.DELIVERED);  // mark as used — prevents reuse
            repository.save(r);
            return true;
        }
    }
    return false;
}

private String generateOtpCode(int length) {
    // SecureRandom is cryptographically secure — not Math.random()
    return String.format("%0" + length + "d",
            new SecureRandom().nextInt((int) Math.pow(10, length)));
}
```

**OTP security practices:**
- Use `SecureRandom`, not `Math.random()` or `Random`
- Set an expiry (5–10 minutes typical)
- Invalidate the OTP on successful verification (prevent reuse)
- Limit verification attempts (add a `verifyAttempts` counter)
- Use constant-time comparison (or just `equals()` — timing attacks rare for OTP)

---

### 6. `@Retryable` on Provider Failure

```java
@Retryable(
    retryFor = SmsSendProviderException.class,
    maxAttempts = 3,
    backoff = @Backoff(delay = 1000, multiplier = 2)  // 1s → 2s → 4s
)
public SmsResponse sendSms(SendSmsRequest req) {
    SmsRecord record = initRecord(req.to(), req.from(), req.body(),
                                   req.smsType(), req.correlationId());
    return doSend(record, req.from());
}
```

After 3 failed attempts, the exception propagates and the `SmsRecord` is marked `FAILED`.

---

### 7. Async SMS Sending

```java
@Service
public class AsyncSmsService {

    @Async("smsTaskExecutor")
    public CompletableFuture<SmsResponse> sendSmsAsync(SendSmsRequest req) {
        return CompletableFuture.completedFuture(smsService.sendSms(req));
    }

    @Async("smsTaskExecutor")
    public CompletableFuture<SmsResponse> sendOtpAsync(OtpRequest req) {
        return CompletableFuture.completedFuture(smsService.sendOtp(req));
    }
}
```

The controller returns `202 Accepted` for async sends:
```java
@PostMapping("/async/send")
public ResponseEntity<String> sendAsync(@Valid @RequestBody SendSmsRequest req) {
    asyncSmsService.sendSmsAsync(req);   // fire and forget from HTTP perspective
    return ResponseEntity.accepted().body("SMS queued for delivery");
}
```

---

### 8. SMS Audit Records

```java
@Entity
@Table(name = "sms_records")
public class SmsRecord {
    @Id private String id;                       // UUID
    private String toNumber;
    private String fromNumber;
    private String body;
    @Enumerated(EnumType.STRING) private SmsStatus status;    // PENDING, SENT, DELIVERED, FAILED
    @Enumerated(EnumType.STRING) private SmsType smsType;     // OTP, NOTIFICATION, MARKETING
    @Enumerated(EnumType.STRING) private SmsProvider provider; // TWILIO, AWS_SNS, MOCK
    private String providerMessageId;  // Twilio SID or SNS messageId
    private int attemptCount;
    private String errorMessage;
    private String correlationId;      // links SMS to the triggering business event
    private Instant createdAt;
    private Instant sentAt;
    // OTP fields:
    private String otpCode;
    private Instant otpExpiresAt;
}
```

---

### 9. Bulk SMS

```java
public List<SmsResponse> sendBulk(BulkSmsRequest req) {
    return req.messages().stream()
            .map(this::sendSms)
            .collect(Collectors.toList());
}
```

For parallel delivery, use `sendBulkAsync()` which submits each message to the thread pool.

---

### 10. Custom HealthIndicator

```java
@Component
public class SmsHealthIndicator implements HealthIndicator {

    private final SmsSenderProvider provider;

    @Override
    public Health health() {
        try {
            boolean healthy = provider.isHealthy();
            return healthy
                ? Health.up().withDetail("provider", provider.providerName()).build()
                : Health.down().withDetail("provider", provider.providerName())
                               .withDetail("reason", "Provider health check failed").build();
        } catch (Exception e) {
            return Health.down(e).withDetail("provider", provider.providerName()).build();
        }
    }
}
```

Accessible at `GET /actuator/health` — shows `sms` component status.

---

## REST API Reference

**Base URL:** `http://localhost:8080`

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/sms/send` | Send a single SMS |
| `POST` | `/api/sms/async/send` | Async SMS — returns 202 immediately |
| `POST` | `/api/sms/bulk` | Send multiple SMS messages |
| `POST` | `/api/sms/otp/send` | Generate and send OTP |
| `POST` | `/api/sms/otp/verify` | Verify OTP code |
| `POST` | `/api/sms/retry/{id}` | Retry a FAILED SMS |
| `GET` | `/api/sms/audit` | Paginated SMS audit log |
| `GET` | `/api/sms/audit/{id}` | Get SMS record by ID |
| `GET` | `/api/sms/audit/stats` | Count by status |
| `GET` | `/actuator/health` | Health check including SMS provider |

### Example Requests

```bash
# Send SMS (MOCK provider — free, logs to console)
curl -X POST http://localhost:8080/api/sms/send \
  -H "Content-Type: application/json" \
  -d '{"to":"+14155551234","body":"Hello from Spring SMS Masterclass!"}'

# Send OTP
curl -X POST http://localhost:8080/api/sms/otp/send \
  -H "Content-Type: application/json" \
  -d '{"to":"+14155551234"}'

# Verify OTP
curl -X POST http://localhost:8080/api/sms/otp/verify \
  -H "Content-Type: application/json" \
  -d '{"to":"+14155551234","code":"847293"}'

# Async SMS
curl -X POST http://localhost:8080/api/sms/async/send \
  -H "Content-Type: application/json" \
  -d '{"to":"+14155551234","body":"Async delivery"}'
# Returns 202 Accepted immediately

# Audit log
curl "http://localhost:8080/api/sms/audit?page=0&size=20"
```

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+

### Run with Mock Provider (default — no credentials needed)

```bash
cd 20-spring-sms-masterclass
./mvnw spring-boot:run
```

All SMS are logged to the console — no external services required.

### Run with Twilio

```bash
TWILIO_ACCOUNT_SID=ACxxxxxx TWILIO_AUTH_TOKEN=xxxxxx \
  ./mvnw spring-boot:run \
  -Dspring-boot.run.arguments="--app.sms.provider=TWILIO --app.sms.twilio-from-number=+15005550006"
```

### Run with AWS SNS

```bash
AWS_ACCESS_KEY=AKIAxxxxx AWS_SECRET_KEY=xxxxxxxxx \
  ./mvnw spring-boot:run \
  -Dspring-boot.run.arguments="--app.sms.provider=AWS_SNS --app.sms.aws-region=us-east-1"
```

---

## Configuration Reference

```yaml
app:
  sms:
    provider: MOCK          # TWILIO | AWS_SNS | MOCK

    # Twilio
    twilio-account-sid: ${TWILIO_ACCOUNT_SID:}
    twilio-auth-token: ${TWILIO_AUTH_TOKEN:}
    twilio-from-number: "+15005550006"

    # AWS SNS
    aws-access-key: ${AWS_ACCESS_KEY:}
    aws-secret-key: ${AWS_SECRET_KEY:}
    aws-region: us-east-1
    aws-sns-topic-arn:       # leave blank for direct SMS

    # OTP
    otp-length: 6            # digits in OTP code
    otp-expiry-minutes: 5    # OTP validity window

    # Retry
    max-retry-attempts: 3
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| Strategy pattern | `SmsSenderProvider.java` | Interface + `@ConditionalOnProperty` — swap providers with zero code changes; only config changes |
| `@ConditionalOnProperty` | Provider classes | `matchIfMissing = true` on `MockSmsProvider` — ensures a default bean exists even without config |
| Twilio SDK | `TwilioSmsProvider.java` | `Twilio.init(sid, token)` once at startup; `Message.creator(to, from, body).create()` per message |
| AWS SNS direct SMS | `AwsSnsSmsProvider.java` | `PublishRequest.builder().phoneNumber(to).message(body)` — no topic needed for direct SMS |
| OTP security | `SmsService.java` | `SecureRandom` (not `Math.random()`); persist with expiry; mark DELIVERED on success to prevent reuse |
| `@Retryable` | `SmsService.java` | Catches `SmsSendProviderException`; exponential backoff (`multiplier=2`); after max attempts, propagates |
| `@Async` | `AsyncSmsService.java` | `@Async("smsTaskExecutor")` on named pool; HTTP responds 202 before provider call completes |
| Audit records | `SmsRecord.java` | `correlationId` links SMS to business event; track `providerMessageId` for delivery status webhook |
| `isHealthy()` | `SmsHealthIndicator.java` | Provider-specific probe (Twilio: fetch account; SNS: listTopics); surfaced at `/actuator/health` |
| `@PreDestroy` | `AwsSnsSmsProvider.java` | Close `SnsClient` on shutdown — prevents connection pool leaks |
