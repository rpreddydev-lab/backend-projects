# 04 — Spring Boot Security with Keycloak

## What Is This Project?

A production-grade Spring Boot REST API demonstrating **OAuth2 / OpenID Connect (OIDC) security using Keycloak** as the identity provider. It shows how to configure Spring Security as an OAuth2 Resource Server, extract custom roles from Keycloak JWTs, implement role hierarchies, add security headers, and support multi-tenant authentication — all tested against a real Keycloak container.

## Why Does It Exist?

Securing a REST API with OAuth2 is conceptually simple but has many sharp edges:

| Common mistake | Correct approach shown here |
|---|---|
| Using HTTP Basic or session-based auth for APIs | STATELESS JWT resource server — no session |
| Reading roles from the wrong JWT claim path | `KeycloakRealmRoleConverter` — handles `realm_access.roles` AND `resource_access.<client>.roles` |
| Trusting the JWT `iss` claim blindly in multi-tenant apps | Allowlist of known issuer URIs in `TenantJwtDecoderResolver` |
| Mixing coarse and fine-grained security rules | URL-level rules in `SecurityConfig` + method-level `@PreAuthorize` |
| Not validating JWT `aud` (audience) claim | `AudienceValidator` bean |
| No defense-in-depth HTTP headers | HSTS, CSP, X-Frame-Options in `SecurityConfig` |
| Using `Thread.sleep()` to wait for Keycloak in tests | Testcontainers singleton pattern in `BaseIntegrationTest` |

## How Is It Implemented?

```
Client (Postman / curl / app)
       │
       │  Bearer <JWT token>
       ▼
Spring Security Filter Chain
       │
       ├─ StatelessSessionManagement: never create HttpSession
       ├─ JwtDecoder: validate signature against Keycloak JWKS endpoint
       │             check expiry, issuer, audience
       ├─ KeycloakJwtAuthenticationConverter: extract roles → GrantedAuthority
       │             realm_access.roles → ROLE_user, ROLE_manager, ROLE_admin
       │             resource_access.roles → ROLE_product:read etc.
       ├─ URL authorization rules: /api/admin/** → hasRole("admin")
       └─ @PreAuthorize on methods: fine-grained per-operation security
```

For multi-tenant mode, a `TenantResolvingFilter` reads the tenant ID from the request (header or subdomain), `TenantJwtDecoderResolver` selects the right JwtDecoder from its allowlist cache, and `TenantContext` (ThreadLocal) stores the active tenant for downstream services.

---

## Table of Contents
1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Security Concepts Covered](#security-concepts-covered)
   - [1. OAuth2 Resource Server Setup](#1-oauth2-resource-server-setup)
   - [2. Keycloak JWT Role Extraction](#2-keycloak-jwt-role-extraction)
   - [3. URL-Level Authorization](#3-url-level-authorization)
   - [4. Method-Level Security with @PreAuthorize](#4-method-level-security-with-preauthorize)
   - [5. Role Hierarchy](#5-role-hierarchy)
   - [6. Audience Validation](#6-audience-validation)
   - [7. Security Headers](#7-security-headers)
   - [8. Multi-Tenant Authentication](#8-multi-tenant-authentication)
   - [9. Security Event Auditing](#9-security-event-auditing)
4. [REST API Reference](#rest-api-reference)
5. [Keycloak Setup](#keycloak-setup)
6. [Running the Application](#running-the-application)
7. [Running the Tests](#running-the-tests)
8. [Configuration](#configuration)
9. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `spring-boot-starter-security` | Spring Security core |
| `spring-boot-starter-oauth2-resource-server` | JWT validation, JWKS fetching |
| `spring-boot-starter-web` | REST API |
| `spring-boot-starter-data-jpa` | Audit event persistence |
| `h2` | In-memory DB (prod would use PostgreSQL) |
| `spring-boot-starter-actuator` | Health and info endpoints |
| `testcontainers` (Keycloak) | Real Keycloak in tests |
| `rest-assured` | Integration test HTTP client |
| `dasniko/testcontainers-keycloak` | Keycloak Testcontainer |

| Property | Value |
|---|---|
| **Port** | `8080` |
| **Java** | 21 |
| **Spring Boot** | 3.2.3 |
| **Package** | `com.security.keycloak` |

---

## Project Structure

```
src/main/java/com/security/keycloak/
│
├── config/
│   ├── SecurityConfig.java                   # ★ Filter chain: stateless, JWT, URL rules, headers
│   ├── JwtDecoderConfig.java                 # JwtDecoder bean: audience validator wired in
│   └── WebClientConfig.java                  # WebClient for downstream calls with Bearer forwarding
│
├── security/
│   ├── KeycloakRealmRoleConverter.java        # ★ realm_access.roles → ROLE_* GrantedAuthority
│   ├── KeycloakJwtAuthenticationConverter.java# Delegates to KeycloakRealmRoleConverter
│   ├── AudienceValidator.java                 # Validates "aud" claim in JWT
│   ├── RoleHierarchyConfig.java               # admin > manager > user
│   └── SecurityEventListener.java            # AuthenticationFailureBadCredentials → audit log
│
├── multitenancy/
│   ├── TenantContext.java                     # ThreadLocal tenant ID storage
│   ├── TenantResolvingFilter.java             # Servlet filter: X-Tenant-ID header → TenantContext
│   └── TenantJwtDecoderResolver.java          # Allowlist of tenant→issuer mappings, decoder cache
│
├── controller/
│   ├── PublicController.java                  # /api/public/** — no auth required
│   ├── UserController.java                    # /api/user/** — ROLE_user required
│   ├── ManagerController.java                 # /api/manager/** — ROLE_manager
│   ├── AdminController.java                   # /api/admin/** — ROLE_admin
│   └── ProductController.java                 # /api/products — fine-grained @PreAuthorize
│
├── service/
│   ├── ProductService.java                    # Business logic
│   └── AuditService.java                      # Persists security audit events
│
├── model/
│   ├── Product.java
│   └── AuditEvent.java                        # @Entity: who, what, when, result
│
└── exception/
    └── GlobalExceptionHandler.java            # 401/403 error responses

src/test/java/com/security/keycloak/
├── BaseIntegrationTest.java                   # ★ Singleton Testcontainers Keycloak
├── PublicEndpointTest.java                    # No-auth endpoints pass
├── ProductControllerTest.java                 # Role-based access to products
├── AdminControllerTest.java                   # Admin-only endpoints
├── ManagerControllerTest.java                 # Manager endpoints
├── UserControllerTest.java                    # User endpoints
├── TokenValidationTest.java                   # Expired/tampered tokens rejected
├── MultiTenancyTest.java                      # Tenant routing via header
├── AudienceValidatorTest.java                 # Unit test for audience check
└── KeycloakRealmRoleConverterTest.java        # Unit test role extraction

src/test/resources/keycloak/
└── test-realm.json                            # Full realm export: users, roles, client, mappers
```

---

## Security Concepts Covered

### 1. OAuth2 Resource Server Setup

**File:** `config/SecurityConfig.java`

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true, securedEnabled = true)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // No sessions — every request authenticated via JWT
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // No CSRF — not needed for stateless Bearer token APIs
            .csrf(AbstractHttpConfigurer::disable)

            // OAuth2 Resource Server: validate JWT signature, expiry, issuer
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtAuthenticationConverter)))

            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/public/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/products/**").authenticated()
                .requestMatchers("/api/user/**").hasRole("user")
                .requestMatchers("/api/manager/**").hasAnyRole("manager", "admin")
                .requestMatchers("/api/admin/**").hasRole("admin")
                .anyRequest().authenticated()
            );

        return http.build();
    }
}
```

Spring auto-fetches Keycloak's JWKS endpoint (`/realms/<realm>/protocol/openid-connect/certs`) using the `issuer-uri` property. Tokens are validated locally (no round-trip to Keycloak on each request).

---

### 2. Keycloak JWT Role Extraction

**File:** `security/KeycloakRealmRoleConverter.java`

Keycloak puts roles in a non-standard location. Spring's default converter looks at `scope` claim — not at Keycloak's `realm_access.roles`. This converter fixes that:

**Keycloak JWT structure:**
```json
{
  "realm_access": {
    "roles": ["user", "manager", "default-roles-masterclass"]
  },
  "resource_access": {
    "masterclass-client": {
      "roles": ["product:read", "order:write"]
    }
  }
}
```

**The converter:**
```java
@Override
public Collection<GrantedAuthority> convert(Jwt jwt) {
    return Stream.concat(
        extractRealmRoles(jwt).stream(),    // ROLE_user, ROLE_manager
        extractClientRoles(jwt).stream()    // ROLE_product:read, ROLE_order:write
    ).collect(Collectors.toSet());
}

private List<GrantedAuthority> extractRealmRoles(Jwt jwt) {
    Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
    if (realmAccess == null) return List.of();

    List<String> roles = (List<String>) realmAccess.getOrDefault("roles", List.of());
    return roles.stream()
        .filter(role -> !isBuiltinRole(role))   // skip offline_access, uma_authorization
        .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
        .toList();
}
```

---

### 3. URL-Level Authorization

**File:** `config/SecurityConfig.java`

URL rules provide coarse-grained access control. **Rule evaluation is top-to-bottom — first match wins:**

```java
.authorizeHttpRequests(auth -> auth
    // 1. Public — no auth
    .requestMatchers("/actuator/health", "/actuator/info").permitAll()
    .requestMatchers("/api/public/**").permitAll()

    // 2. Read-only — any authenticated user
    .requestMatchers(HttpMethod.GET, "/api/products/**").authenticated()

    // 3. Role-based
    .requestMatchers("/api/user/**").hasRole("user")
    .requestMatchers("/api/manager/**").hasAnyRole("manager", "admin")
    .requestMatchers("/api/admin/**").hasRole("admin")
    .requestMatchers("/actuator/**").hasRole("admin")  // actuator beyond health/info

    // 4. Everything else — authenticated (fallback)
    .anyRequest().authenticated()
)
```

---

### 4. Method-Level Security with `@PreAuthorize`

Fine-grained control per method using Spring EL expressions:

```java
@RestController
@RequestMapping("/api/products")
public class ProductController {

    @GetMapping
    // Any authenticated user can list products (URL rule above allows GET)
    public List<Product> listAll() { ... }

    @PostMapping
    @PreAuthorize("hasRole('manager') or hasRole('admin')")
    public Product create(@RequestBody Product product) { ... }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('manager') or hasRole('admin')")
    public Product update(@PathVariable Long id, @RequestBody Product product) { ... }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('admin')")   // only admins can delete
    public void delete(@PathVariable Long id) { ... }

    @GetMapping("/mine")
    @PreAuthorize("#userId == authentication.name")   // user can only see their own
    public List<Product> getByOwner(@RequestParam String userId) { ... }
}
```

`@EnableMethodSecurity(prePostEnabled = true)` must be on a `@Configuration` class. Expressions available: `hasRole()`, `hasAnyRole()`, `hasAuthority()`, `isAuthenticated()`, `#param == authentication.name`, `@myBean.check(...)`.

---

### 5. Role Hierarchy

**File:** `security/RoleHierarchyConfig.java`

Without a hierarchy, `hasRole("user")` would deny access to a manager even though a manager *is* a user. The hierarchy propagates permissions upward:

```java
@Bean
public RoleHierarchy roleHierarchy() {
    return RoleHierarchyImpl.fromHierarchy("""
        ROLE_admin > ROLE_manager
        ROLE_manager > ROLE_user
    """);
}

@Bean
public DefaultMethodSecurityExpressionHandler methodSecurityExpressionHandler(
        RoleHierarchy roleHierarchy) {
    var handler = new DefaultMethodSecurityExpressionHandler();
    handler.setRoleHierarchy(roleHierarchy);
    return handler;
}
```

Now:
- `admin` token → `hasRole("admin")` ✅, `hasRole("manager")` ✅, `hasRole("user")` ✅
- `manager` token → `hasRole("admin")` ❌, `hasRole("manager")` ✅, `hasRole("user")` ✅
- `user` token → `hasRole("admin")` ❌, `hasRole("manager")` ❌, `hasRole("user")` ✅

---

### 6. Audience Validation

**File:** `security/AudienceValidator.java`, `config/JwtDecoderConfig.java`

The `aud` (audience) claim in a JWT tells the resource server whether the token was issued *for* it. Without audience validation, a token issued for `client-A` would be accepted by `client-B` (token substitution attack):

```java
public class AudienceValidator implements OAuth2TokenValidator<Jwt> {

    private final String expectedAudience;   // "masterclass-client"

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        if (jwt.getAudience().contains(expectedAudience)) {
            return OAuth2TokenValidatorResult.success();
        }
        return OAuth2TokenValidatorResult.failure(
            new OAuth2Error("invalid_token",
                "Token audience is invalid. Expected: " + expectedAudience, null));
    }
}

// Wire it into the JwtDecoder:
@Bean
JwtDecoder jwtDecoder() {
    NimbusJwtDecoder decoder = JwtDecoders.fromOidcIssuerLocation(issuerUri);
    OAuth2TokenValidator<Jwt> validators = new DelegatingOAuth2TokenValidator<>(
        JwtValidators.createDefaultWithIssuer(issuerUri),  // default: expiry, issuer, nbf
        new AudienceValidator("masterclass-client")         // custom: audience check
    );
    decoder.setJwtValidator(validators);
    return decoder;
}
```

---

### 7. Security Headers

**File:** `config/SecurityConfig.java`

Defense-in-depth HTTP headers added to every response:

```java
.headers(headers -> headers
    // Force HTTPS for 1 year (include all subdomains)
    .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31536000))
    // Allow only scripts/styles from self; block iframing
    .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; frame-ancestors 'none'"))
    // Don't include full URL in Referer header on cross-origin requests
    .referrerPolicy(r -> r.policy(STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
    // X-Frame-Options: DENY — prevent clickjacking
    .frameOptions(frame -> frame.deny())
)
```

---

### 8. Multi-Tenant Authentication

**Files:** `multitenancy/TenantResolvingFilter.java`, `TenantJwtDecoderResolver.java`, `TenantContext.java`

Each tenant has its own Keycloak realm with different signing keys. Requests carry an `X-Tenant-ID` header. The tenant ID resolves to an issuer URI from a security allowlist:

```java
// 1. Servlet filter reads header → TenantContext (ThreadLocal)
@Component
public class TenantResolvingFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, ...) {
        String tenantId = request.getHeader("X-Tenant-ID");
        TenantContext.set(tenantId != null ? tenantId : "masterclass");
        try {
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();   // prevent ThreadLocal leak in thread pools
        }
    }
}

// 2. Allowlist prevents issuer spoofing
private final Map<String, String> tenantIssuerMap = Map.of(
    "masterclass", "http://keycloak:8080/realms/masterclass",
    "tenant-a",    "http://keycloak:8080/realms/tenant-a"
    // Any issuer NOT in this map → JwtException → 401
);

// 3. Lazy decoder cache: computeIfAbsent prevents duplicate OIDC discovery
private final Map<String, JwtDecoder> decoderCache = new ConcurrentHashMap<>();

public JwtDecoder resolve(String tenantId) {
    String issuerUri = tenantIssuerMap.get(tenantId);  // allowlist check
    if (issuerUri == null) throw new JwtException("Unknown tenant: " + tenantId);
    return decoderCache.computeIfAbsent(issuerUri,
        uri -> JwtDecoders.fromOidcIssuerLocation(uri));
}
```

---

### 9. Security Event Auditing

**File:** `security/SecurityEventListener.java`, `service/AuditService.java`

Spring Security publishes application events for authentication successes and failures. Listening to them enables a security audit trail:

```java
@Component
public class SecurityEventListener {
    @EventListener
    public void onAuthenticationFailure(AuthenticationFailureBadCredentialsEvent event) {
        auditService.record(
            event.getAuthentication().getName(),
            "LOGIN_FAILURE",
            "Bad credentials",
            "FAILURE"
        );
    }

    @EventListener
    public void onAuthorizationFailure(AuthorizationDeniedEvent event) {
        auditService.record(
            event.getAuthentication().get().getName(),
            "ACCESS_DENIED",
            event.getAuthorizationDecision().toString(),
            "FAILURE"
        );
    }
}
```

---

## REST API Reference

| Method | Endpoint | Required Role | Description |
|---|---|---|---|
| `GET` | `/api/public/health` | None | Public health check |
| `GET` | `/api/public/info` | None | App info |
| `GET` | `/api/user/profile` | `user` | Current user profile |
| `GET` | `/api/user/dashboard` | `user` | User dashboard |
| `GET` | `/api/manager/reports` | `manager` | Manager reports |
| `POST` | `/api/manager/users/{id}/deactivate` | `manager` | Deactivate user |
| `GET` | `/api/admin/users` | `admin` | List all users |
| `DELETE` | `/api/admin/users/{id}` | `admin` | Delete user |
| `GET` | `/api/products` | authenticated | List products |
| `POST` | `/api/products` | `manager` or `admin` | Create product |
| `DELETE` | `/api/products/{id}` | `admin` | Delete product |

---

## Keycloak Setup

### Realm Configuration (automated for tests)

The `src/test/resources/keycloak/test-realm.json` realm export contains:
- Realm: `masterclass`
- Client: `masterclass-client` (confidential, service account enabled)
- Roles: `user`, `manager`, `admin`
- Users: `alice` (user), `bob` (manager), `charlie` (admin) — password: `password`
- Protocol mapper: adds `masterclass-client` to the `aud` claim of every token

### Manual Keycloak Setup (for running the app)
```bash
# Start Keycloak
docker run -d --name keycloak \
  -p 8180:8080 \
  -e KEYCLOAK_ADMIN=admin \
  -e KEYCLOAK_ADMIN_PASSWORD=admin \
  quay.io/keycloak/keycloak:24.0.1 start-dev

# Import the realm
docker exec keycloak /opt/keycloak/bin/kc.sh import \
  --file /tmp/test-realm.json

# Get a token for alice:
curl -X POST http://localhost:8180/realms/masterclass/protocol/openid-connect/token \
  -d "grant_type=password&client_id=masterclass-client&client_secret=secret&username=alice&password=password"
```

---

## Running the Application

```bash
cd 04-spring-security-keycloak

# With real Keycloak running:
mvn spring-boot:run

# Call an endpoint:
TOKEN=$(curl -s -X POST http://localhost:8180/realms/masterclass/protocol/openid-connect/token \
  -d "grant_type=password&client_id=masterclass-client&client_secret=secret&username=alice&password=password" \
  | jq -r '.access_token')

curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/user/profile
```

---

## Running the Tests

Tests start a **real Keycloak** via Testcontainers — no manual setup needed:

```bash
mvn test
```

**Singleton container pattern** (`BaseIntegrationTest.java`):
- One Keycloak container starts for the entire test suite (not per class)
- `@DynamicPropertySource` overrides `issuer-uri` with the container's URL
- Tests get real tokens from the real Keycloak inside the container

---

## Configuration

```properties
# Keycloak issuer URI (Keycloak auto-exposes JWKS at <issuer-uri>/protocol/openid-connect/certs)
spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8180/realms/masterclass

# Custom security properties
app.security.keycloak.client-id=masterclass-client
app.security.filter-builtin-roles=true

# Multi-tenancy issuer allowlist
app.multitenancy.tenants.masterclass=http://localhost:8180/realms/masterclass
app.multitenancy.tenants.tenant-a=http://localhost:8180/realms/tenant-a
```

---

## Key Learning Points

| Concept | File to read |
|---|---|
| Full security filter chain setup | `config/SecurityConfig.java` |
| Extracting Keycloak roles from JWT | `security/KeycloakRealmRoleConverter.java` |
| Audience validation | `security/AudienceValidator.java` + `config/JwtDecoderConfig.java` |
| Method-level `@PreAuthorize` | `controller/ProductController.java` |
| Role hierarchy | `security/RoleHierarchyConfig.java` |
| Multi-tenant JWT decoder routing | `multitenancy/TenantJwtDecoderResolver.java` |
| Tenant ID from request header | `multitenancy/TenantResolvingFilter.java` |
| Security event auditing | `security/SecurityEventListener.java` |
| Testcontainers Keycloak singleton | `BaseIntegrationTest.java` |
| Realm with users/roles/mappers | `src/test/resources/keycloak/test-realm.json` |
