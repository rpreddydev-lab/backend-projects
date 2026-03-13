# 47 — Spring Vault Secrets

## What Is This Project?

A comprehensive reference for **secrets management in Spring Boot** — the topic that separates junior from senior engineers in interviews. Covers HashiCorp Vault, Jasypt encrypted properties, secret rotation without restart, and Testcontainers-based Vault integration testing.

**Port:** `8119` | **Java:** 21 | **Spring Boot:** 3.2.3

---

## Topics to Cover

### 1. Why Not Plain `application.yml`?

Hardcoded secrets in config files are the #1 source of credential breaches:
- Checked into Git → permanent history
- Available to everyone with repo access
- No rotation, no audit trail, no expiry

Proper solution hierarchy:
1. **Environment variables** — minimum viable security
2. **Jasypt** — encrypt values in `application.yml` (symmetric key)
3. **HashiCorp Vault** — centralised, audited, dynamic secrets
4. **Cloud-native** — AWS Secrets Manager, Azure Key Vault, GCP Secret Manager

---

### 2. Environment Variables — Baseline

```yaml
# application.yml — reference env vars, never hardcode
spring:
  datasource:
    url: ${DB_URL:jdbc:h2:mem:testdb}
    username: ${DB_USERNAME:sa}
    password: ${DB_PASSWORD:}
```

```bash
export DB_URL=jdbc:postgresql://prod-host:5432/appdb
export DB_USERNAME=appuser
export DB_PASSWORD=s3cr3t
java -jar app.jar
```

Spring also accepts:
```bash
java -DSPRING_DATASOURCE_PASSWORD=s3cr3t -jar app.jar  # system property
java -jar app.jar --spring.datasource.password=s3cr3t  # command-line arg
```

---

### 3. Jasypt — Encrypted Properties

Encrypts specific values in `application.yml` using a symmetric key.

```xml
<!-- pom.xml -->
<dependency>
    <groupId>com.github.ulisesbocchio</groupId>
    <artifactId>jasypt-spring-boot-starter</artifactId>
    <version>3.0.5</version>
</dependency>
```

#### Encrypt a value
```bash
mvn jasypt:encrypt-value \
  -Djasypt.encryptor.password=my-encryption-key \
  -Djasypt.plugin.value="my-db-password"
# Output: ENC(xH9a2b3c4d5e6f7g...)
```

#### Use encrypted value in YAML
```yaml
spring:
  datasource:
    password: ENC(xH9a2b3c4d5e6f7g...)
```

#### Provide decryption key at runtime (NEVER put it in YAML)
```bash
# Environment variable (preferred)
export JASYPT_ENCRYPTOR_PASSWORD=my-encryption-key
java -jar app.jar

# Or command-line arg
java -jar app.jar --jasypt.encryptor.password=my-encryption-key
```

Interview points:
- `ENC(...)` is the marker — Jasypt decrypts on startup before injecting into `@Value`
- Use `jasypt.encryptor.algorithm=PBEWithMD5AndTripleDES` (default is PBEWITHHMACSHA512ANDAES_256)
- Encryption key must be kept separate from codebase (e.g., K8s secret, CI/CD secret)

---

### 4. HashiCorp Vault

#### Core Concepts

| Concept | Explanation |
|---------|-------------|
| **Secrets Engine** | Plugin that stores/generates secrets (KV, Database, PKI, AWS) |
| **KV Engine** | Key-value store — static secrets (v1 unversioned, v2 versioned) |
| **Dynamic Secrets** | Vault generates DB credentials on-demand; auto-revoked on lease expiry |
| **Auth Methods** | Token, AppRole, Kubernetes, AWS IAM |
| **Policies** | ACL — which paths a token can read/write |
| **Lease** | TTL on a secret; auto-renewed or expires |

#### Spring Cloud Vault Configuration

```yaml
# application.yml
spring:
  cloud:
    vault:
      enabled: true
      host: localhost
      port: 8200
      scheme: http
      authentication: TOKEN           # or APPROLE, KUBERNETES
      token: ${VAULT_TOKEN:dev-token}
      kv:
        enabled: true
        backend: secret               # Vault mount path
        default-context: my-app      # secret/my-app
        application-name: my-app
  config:
    import: "vault://"               # Spring Boot 3: pull from Vault at startup
```

#### What it reads
```
Vault path: secret/my-app  →  injected as Spring properties
Vault path: secret/my-app/default  →  overrides above
```

#### Using Vault Secrets
```java
@Value("${database.password}")   // transparently resolved from Vault KV
private String dbPassword;

@ConfigurationProperties(prefix = "database")
record DatabaseConfig(String url, String username, String password) {}
```

---

### 5. Dynamic Database Credentials (Advanced)

```yaml
spring:
  cloud:
    vault:
      database:
        enabled: true
        role: my-app-role            # Vault role that generates DB credentials
        backend: database            # Vault secrets engine mount
```

Flow:
1. App starts → Vault generates a unique DB username/password for this instance
2. Credentials have a TTL (e.g., 1 hour)
3. Spring Cloud Vault auto-renews lease before expiry
4. On app shutdown → credentials revoked immediately

Benefits: each app instance has unique credentials; credential breach is auto-limited by TTL.

---

### 6. AppRole Authentication (Production Pattern)

Token auth is for development. Production uses **AppRole**:

```yaml
spring:
  cloud:
    vault:
      authentication: APPROLE
      app-role:
        role-id: ${VAULT_ROLE_ID}           # stored in config (not sensitive)
        secret-id: ${VAULT_SECRET_ID}       # stored in K8s secret or CI/CD
        app-role-path: approle
```

Flow:
1. DevOps creates a Vault role with attached policies
2. `role-id` is static — safe to commit (it's just an identifier)
3. `secret-id` rotates frequently — delivered via K8s secret, Vault Agent, or CI/CD

---

### 7. Kubernetes Auth (Cloud-Native)

```yaml
spring:
  cloud:
    vault:
      authentication: KUBERNETES
      kubernetes:
        role: my-app
        service-account-token-file: /var/run/secrets/kubernetes.io/serviceaccount/token
```

Flow:
1. K8s injects a service account JWT into every pod at `/var/run/secrets/...`
2. App sends JWT to Vault → Vault validates with K8s API → returns Vault token
3. No static credentials needed — Vault trusts K8s identity

---

### 8. Secret Rotation Without Restart — `@RefreshScope`

```java
@RefreshScope                    // bean re-created when /actuator/refresh is POSTed
@ConfigurationProperties(prefix = "app.secret")
public class SecretConfig {
    private String apiKey;
    private String dbPassword;
}
```

```bash
# After rotating secret in Vault, trigger refresh:
POST http://localhost:8119/actuator/refresh

# Spring Cloud Bus: broadcast refresh to all instances at once
POST http://localhost:8119/actuator/busrefresh
```

Interview point: `@RefreshScope` creates a scoped proxy — the bean is a lazy proxy; actual bean is re-created on first access after refresh.

---

### 9. Testcontainers — Vault Integration Test

```java
@SpringBootTest
@Testcontainers
class VaultIntegrationTest {

    @Container
    static VaultContainer<?> vault = new VaultContainer<>("hashicorp/vault:1.15")
            .withVaultToken("dev-token");

    @DynamicPropertySource
    static void vaultProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.vault.host", vault::getHost);
        registry.add("spring.cloud.vault.port", () -> vault.getMappedPort(8200));
        registry.add("spring.cloud.vault.token", () -> "dev-token");
        registry.add("spring.cloud.vault.enabled", () -> "true");
    }

    @BeforeAll
    static void setup() {
        // Write test secrets to Vault before tests run
        vault.execInContainer("vault", "kv", "put", "secret/my-app",
                "database.password=test-secret");
    }
}
```

---

### 10. AWS Secrets Manager (Cloud Alternative)

```xml
<dependency>
    <groupId>io.awspring.cloud</groupId>
    <artifactId>spring-cloud-aws-starter-secrets-manager</artifactId>
</dependency>
```

```yaml
spring:
  config:
    import: "aws-secretsmanager:/my-app/prod/database"
  cloud:
    aws:
      region:
        static: us-east-1
```

Secret stored as JSON in AWS: `{"username":"appuser","password":"s3cr3t"}` → injected as `${username}`, `${password}`.

---

### 11. Vault Audit Trail

One of Vault's strongest selling points — every secret access is logged:
```
{
  "time": "2024-01-15T10:30:00Z",
  "type": "request",
  "auth": {"token_policies": ["my-app-policy"]},
  "request": {"operation": "read", "path": "secret/data/my-app"}
}
```

Enables: who accessed what secret, when, from which IP — required for compliance (SOC 2, PCI-DSS, HIPAA).

---

## Running the Project

```bash
# Start Vault in dev mode (local testing)
docker run --rm -p 8200:8200 hashicorp/vault:latest server -dev -dev-root-token-id=dev-token

# Run app with Vault enabled
VAULT_TOKEN=dev-token \
  SPRING_CLOUD_VAULT_ENABLED=true \
  mvn spring-boot:run

# Run without Vault (default — uses H2 + env vars)
cd 47-spring-vault-secrets
mvn spring-boot:run
# App: http://localhost:8119
```
