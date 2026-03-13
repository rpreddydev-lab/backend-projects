# 05 — Spring Security Advanced (Spring Authorization Server)

## What Is This Project?

A self-contained Spring Boot application that implements **a full OAuth2 / OIDC Authorization Server using Spring Authorization Server** — without any external identity provider like Keycloak. It runs both the Authorization Server (issues tokens) and the Resource Server (validates tokens) within the same application on port `8092`.

## Why Does It Exist?

Project 04 teaches OAuth2 *consumption* (validating tokens from an external Keycloak). This project teaches OAuth2 *production* — building the authorization server yourself. Understanding what an authorization server does internally makes you a far better consumer of one.

| Concept | What you learn |
|---|---|
| Spring Authorization Server internals | How token endpoints work, what's registered where |
| PKCE (Proof Key for Code Exchange) | Why public clients (SPAs/mobile) can't use client secrets |
| `client_credentials` grant | Machine-to-machine auth without a user context |
| Token customization | Adding `roles`, `tenant`, custom claims to every JWT |
| Token introspection | How resource servers can validate opaque tokens |
| Scope-based authorization | `SCOPE_read` / `SCOPE_write` instead of roles |
| Multiple filter chains with `@Order` | Authorization Server chain vs Resource Server chain vs Form Login |
| JWT audit filter | Logging every API call with the authenticated principal |

## How Is It Implemented?

Three `SecurityFilterChain` beans registered in order:

```
@Order(1) authorizationServerSecurityFilterChain
    /oauth2/authorize  → Authorization Code redirect
    /oauth2/token      → Token endpoint (all grant types)
    /oauth2/jwks       → Public RSA key (JWKS)
    /oauth2/introspect → Token introspection
    /oauth2/revoke     → Token revocation
    /userinfo          → OIDC userinfo endpoint
    /login             → Form login for Authorization Code flow

@Order(2) resourceServerFilterChain  (matches /api/**)
    Validates Bearer JWT, applies scope-based URL rules
    JwtAuditFilter runs before authentication

@Order(3) defaultSecurityFilterChain
    Form login page for the Authorization Code consent screen
```

```
SPA (PKCE)                      CLI/Service
     │                               │
     │ GET /oauth2/authorize?         │
     │   code_challenge=...          │
     ▼                               │
 Login page (/login)                │ POST /oauth2/token
     │                               │   grant_type=client_credentials
     │ User approves consent         │   client_id=api-client
     │                               │   client_secret=api-secret
     │ Redirect with ?code=...       ▼
     │                         access_token (JWT)
     ▼
 POST /oauth2/token
   grant_type=authorization_code
   code=... code_verifier=...
     │
     ▼
access_token + refresh_token + id_token (JWT)
```

---

## Table of Contents
1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts Covered](#core-concepts-covered)
   - [1. Authorization Server Setup](#1-authorization-server-setup)
   - [2. Registered Clients](#2-registered-clients)
   - [3. PKCE — Authorization Code Flow](#3-pkce--authorization-code-flow)
   - [4. Client Credentials Flow](#4-client-credentials-flow)
   - [5. JWT Token Customization](#5-jwt-token-customization)
   - [6. RSA Key Pair for JWT Signing](#6-rsa-key-pair-for-jwt-signing)
   - [7. Resource Server with Scope-Based Auth](#7-resource-server-with-scope-based-auth)
   - [8. Custom JWT Authentication Converter](#8-custom-jwt-authentication-converter)
   - [9. JWT Audit Filter](#9-jwt-audit-filter)
   - [10. Multiple Security Filter Chains](#10-multiple-security-filter-chains)
4. [REST API Reference](#rest-api-reference)
5. [OAuth2 Endpoints](#oauth2-endpoints)
6. [Getting a Token (Step by Step)](#getting-a-token-step-by-step)
7. [Running the Application](#running-the-application)
8. [Running the Tests](#running-the-tests)
9. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `spring-boot-starter-security` | Spring Security core |
| `spring-authorization-server` | Spring Authorization Server |
| `spring-boot-starter-oauth2-resource-server` | JWT validation (resource server side) |
| `spring-boot-starter-web` | REST API + form login |
| `spring-boot-starter-data-jpa` | User entity persistence |
| `h2` | In-memory database |
| `spring-boot-starter-actuator` | Health endpoints |
| `nimbus-jose-jwt` | RSA key pair generation, JWK set |

| Property | Value |
|---|---|
| **Port** | `8092` |
| **Java** | 21 |
| **Spring Boot** | 3.2.3 |
| **Package** | `com.security` |

---

## Project Structure

```
src/main/java/com/security/
│
├── config/
│   ├── AuthServerConfig.java              # ★ Authorization Server: clients, RSA key, endpoints
│   ├── ResourceServerConfig.java          # Resource Server: JWT validation, scope rules
│   ├── MethodSecurityConfig.java          # @EnableMethodSecurity
│   ├── CustomJwtAuthenticationConverter.java  # Merges SCOPE_* + ROLE_* from JWT
│   └── DataInitializer.java               # Seeds admin/user users on startup
│
├── filter/
│   └── JwtAuditFilter.java                # Logs every API request with principal + scopes
│
├── controller/
│   ├── UserController.java                # /api/users — CRUD, scope + role protected
│   └── AuthInfoController.java            # /api/auth/info — returns decoded token claims
│
├── service/
│   ├── UserService.java                   # Business logic
│   └── CustomUserDetailsService.java      # UserDetailsService for form login
│
├── entity/User.java
├── repository/UserRepository.java
└── dto/UserDto.java
```

---

## Core Concepts Covered

### 1. Authorization Server Setup

**File:** `config/AuthServerConfig.java`

`@Order(1)` — the authorization server filter chain has the highest priority. It intercepts all standard OAuth2 endpoints before the resource server chain:

```java
@Bean
@Order(1)
public SecurityFilterChain authorizationServerSecurityFilterChain(HttpSecurity http) throws Exception {
    // Apply Spring Authorization Server defaults:
    // /oauth2/authorize, /oauth2/token, /oauth2/jwks, /oauth2/introspect, /oauth2/revoke
    OAuth2AuthorizationServerConfiguration.applyDefaultSecurity(http);

    http.getConfigurer(OAuth2AuthorizationServerConfigurer.class)
        .oidc(Customizer.withDefaults());  // enable /userinfo, /connect/register

    http.exceptionHandling(ex -> ex
        .defaultAuthenticationEntryPointFor(
            new LoginUrlAuthenticationEntryPoint("/login"),
            new MediaTypeRequestMatcher(MediaType.TEXT_HTML)  // only redirect browser requests
        )
    );
    return http.build();
}

// Where the authorization server lives
@Bean
public AuthorizationServerSettings authorizationServerSettings() {
    return AuthorizationServerSettings.builder()
        .issuer("http://localhost:8092")  // this becomes the "iss" claim in JWTs
        .build();
}
```

---

### 2. Registered Clients

**File:** `config/AuthServerConfig.java`

Two clients registered in memory (swap to JPA `JdbcRegisteredClientRepository` for production):

```java
// Client 1: SPA — Authorization Code + PKCE (no client secret)
RegisteredClient spaClient = RegisteredClient.withId(UUID.randomUUID().toString())
    .clientId("spa-client")
    .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)  // ← no client_secret
    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
    .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
    .redirectUri("http://localhost:3000/callback")
    .scope(OidcScopes.OPENID).scope(OidcScopes.PROFILE)
    .scope("read").scope("write")
    .clientSettings(ClientSettings.builder()
        .requireProofKey(true)             // ← enforce PKCE
        .requireAuthorizationConsent(true) // ← show consent screen
        .build())
    .tokenSettings(TokenSettings.builder()
        .accessTokenTimeToLive(Duration.ofMinutes(15))
        .refreshTokenTimeToLive(Duration.ofDays(7))
        .reuseRefreshTokens(false)  // ← each refresh rotates the refresh token
        .build())
    .build();

// Client 2: Server-to-server — Client Credentials (no user context)
RegisteredClient apiClient = RegisteredClient.withId(UUID.randomUUID().toString())
    .clientId("api-client")
    .clientSecret(encoder.encode("api-secret"))  // ← hashed with BCrypt
    .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
    .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
    .scope("read").scope("write")
    .build();
```

---

### 3. PKCE — Authorization Code Flow

PKCE (Proof Key for Code Exchange, RFC 7636) prevents authorization code interception attacks for public clients (SPAs, mobile apps) that cannot safely store a client secret.

**How it works:**
```
1. Client generates a random 32-byte code_verifier
2. Client hashes it: code_challenge = BASE64URL(SHA256(code_verifier))
3. Client sends code_challenge to /oauth2/authorize
4. Server stores code_challenge alongside the authorization code
5. Client exchanges code at /oauth2/token, sending code_verifier
6. Server verifies: SHA256(code_verifier) == stored code_challenge
   → If match: issue tokens
   → If mismatch: reject (stolen code is useless without the verifier)
```

**Step 1: Generate PKCE values**
```bash
# Generate code_verifier (43-128 chars, URL-safe)
CODE_VERIFIER=$(openssl rand -base64 32 | tr '+/' '-_' | tr -d '=')

# Compute code_challenge
CODE_CHALLENGE=$(echo -n "$CODE_VERIFIER" | openssl dgst -sha256 -binary | base64 | tr '+/' '-_' | tr -d '=')
```

**Step 2: Authorization request**
```
GET http://localhost:8092/oauth2/authorize
  ?response_type=code
  &client_id=spa-client
  &redirect_uri=http://localhost:3000/callback
  &scope=openid profile read
  &code_challenge=<CODE_CHALLENGE>
  &code_challenge_method=S256
```

**Step 3: Token exchange**
```bash
curl -X POST http://localhost:8092/oauth2/token \
  -d "grant_type=authorization_code" \
  -d "client_id=spa-client" \
  -d "code=<received_code>" \
  -d "redirect_uri=http://localhost:3000/callback" \
  -d "code_verifier=<CODE_VERIFIER>"
```

---

### 4. Client Credentials Flow

For machine-to-machine: no user login, no consent screen. Service authenticates with its own client ID + secret:

```bash
# Get access token
curl -X POST http://localhost:8092/oauth2/token \
  -u "api-client:api-secret" \
  -d "grant_type=client_credentials&scope=read write"

# Response:
{
  "access_token": "eyJraWQ...",
  "token_type": "Bearer",
  "expires_in": 3600,
  "scope": "read write"
}

# Use the token
curl http://localhost:8092/api/users \
  -H "Authorization: Bearer eyJraWQ..."
```

---

### 5. JWT Token Customization

**File:** `config/AuthServerConfig.java` — `OAuth2TokenCustomizer<JwtEncodingContext>`

Add custom claims to every JWT issued by the authorization server:

```java
@Bean
public OAuth2TokenCustomizer<JwtEncodingContext> jwtTokenCustomizer(UserRepository userRepository) {
    return context -> {
        // Add roles claim for Authorization Code tokens (user-context tokens)
        if (context.getTokenType().equals(OAuth2TokenType.ACCESS_TOKEN)) {
            Authentication principal = context.getPrincipal();
            if (principal instanceof UsernamePasswordAuthenticationToken) {
                String username = principal.getName();
                userRepository.findByUsername(username).ifPresent(user -> {
                    context.getClaims().claim("roles", user.getRoles());  // e.g., ["ROLE_ADMIN"]
                    context.getClaims().claim("email", user.getEmail());
                });
            }
        }

        // ID Token (OIDC) — add standard OIDC claims
        if (context.getTokenType().getValue().equals(OidcParameterNames.ID_TOKEN)) {
            context.getClaims().claim("email", /* user email */ "user@example.com");
        }
    };
}
```

**Resulting JWT payload:**
```json
{
  "sub": "alice",
  "iss": "http://localhost:8092",
  "exp": 1704069600,
  "iat": 1704068700,
  "scope": "openid profile read",
  "roles": ["ROLE_USER"],
  "email": "alice@example.com"
}
```

---

### 6. RSA Key Pair for JWT Signing

**File:** `config/AuthServerConfig.java`

JWTs are signed with an RSA private key. Verifiers (resource servers) fetch the matching public key from `/oauth2/jwks`:

```java
@Bean
public JWKSource<SecurityContext> jwkSource() {
    KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    KeyPair keyPair = generator.generateKeyPair();

    RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
        .privateKey((RSAPrivateKey) keyPair.getPrivate())
        .keyID(UUID.randomUUID().toString())   // kid identifies the key in the JWKS
        .build();

    return new ImmutableJWKSet<>(new JWKSet(rsaKey));
}

@Bean
public JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource) {
    return OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource);
}
```

> In production: load the key from a keystore file or AWS KMS / Azure Key Vault. Rotating in-memory keys invalidates all existing tokens on restart.

---

### 7. Resource Server with Scope-Based Auth

**File:** `config/ResourceServerConfig.java`

The same application validates tokens it issued. URL rules use `SCOPE_*` authorities:

```java
@Bean
@Order(2)
public SecurityFilterChain resourceServerFilterChain(HttpSecurity http) throws Exception {
    http
        .securityMatcher("/api/**")
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            // read scope for GET
            .requestMatchers(HttpMethod.GET, "/api/users/**")
                .hasAnyAuthority("SCOPE_read", "ROLE_ADMIN", "ROLE_USER")
            // write scope for mutations
            .requestMatchers(HttpMethod.POST, "/api/users/**")
                .hasAnyAuthority("SCOPE_write", "ROLE_ADMIN")
            // admin only for DELETE
            .requestMatchers(HttpMethod.DELETE, "/api/users/**")
                .hasAuthority("ROLE_ADMIN")
            .anyRequest().authenticated()
        )
        .oauth2ResourceServer(rs -> rs
            .jwt(jwt -> jwt.jwtAuthenticationConverter(new CustomJwtAuthenticationConverter()))
        )
        .addFilterBefore(jwtAuditFilter, UsernamePasswordAuthenticationFilter.class);
    return http.build();
}
```

---

### 8. Custom JWT Authentication Converter

**File:** `config/CustomJwtAuthenticationConverter.java`

Merges scope authorities (`SCOPE_read`) with role authorities (`ROLE_ADMIN`) from the custom `roles` claim:

```java
public class CustomJwtAuthenticationConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtGrantedAuthoritiesConverter scopeConverter =
            new JwtGrantedAuthoritiesConverter();
    // scopeConverter produces: SCOPE_read, SCOPE_write (from "scope" claim)

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Collection<GrantedAuthority> authorities =
            new ArrayList<>(scopeConverter.convert(jwt));

        // Also extract roles from our custom "roles" claim
        List<?> roles = jwt.getClaim("roles");
        if (roles != null) {
            roles.stream()
                .map(Object::toString)
                .map(SimpleGrantedAuthority::new)
                .forEach(authorities::add);
        }
        // Result: [SCOPE_read, SCOPE_write, ROLE_ADMIN]

        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
}
```

---

### 9. JWT Audit Filter

**File:** `filter/JwtAuditFilter.java`

Runs before the authentication filter. Logs every incoming API request with the JWT principal and scopes:

```java
@Component
public class JwtAuditFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            // Decode token (not validate — validation happens later in the chain)
            try {
                String token = authHeader.substring(7);
                Jwt jwt = JwtHelper.decode(token);  // lightweight decode only
                log.info("[AUDIT] {} {} | principal={} scopes={}",
                    request.getMethod(), request.getRequestURI(),
                    jwt.getClaim("sub"), jwt.getClaim("scope"));
            } catch (Exception e) {
                log.debug("[AUDIT] Could not decode JWT: {}", e.getMessage());
            }
        }
        chain.doFilter(request, response);
    }
}
```

---

### 10. Multiple Security Filter Chains

Three chains with explicit `@Order` — Spring evaluates them in priority order:

| Order | Bean | Matches | Purpose |
|---|---|---|---|
| 1 | `authorizationServerSecurityFilterChain` | OAuth2 endpoint paths | Issue tokens, JWKS, consent |
| 2 | `resourceServerFilterChain` | `/api/**` | Validate JWTs, scope rules |
| 3 | `defaultSecurityFilterChain` | everything else | Form login page |

If `@Order` is omitted, chains conflict. The pattern `securityMatcher("/api/**")` on chain 2 ensures it only intercepts API requests, not the OAuth2 endpoints handled by chain 1.

---

## REST API Reference

### Users — `/api/users`
| Method | Endpoint | Required | Description |
|---|---|---|---|
| `GET` | `/api/users` | `SCOPE_read` | List all users |
| `GET` | `/api/users/{id}` | `SCOPE_read` | Get by ID |
| `POST` | `/api/users` | `SCOPE_write` | Create user |
| `PUT` | `/api/users/{id}` | `SCOPE_write` | Update user |
| `DELETE` | `/api/users/{id}` | `ROLE_ADMIN` | Delete user |

### Auth Info — `/api/auth`
| Method | Endpoint | Required | Description |
|---|---|---|---|
| `GET` | `/api/auth/info` | authenticated | Returns all JWT claims for current token |
| `GET` | `/api/auth/principal` | authenticated | Returns principal name and authorities |

---

## OAuth2 Endpoints

All standard endpoints auto-exposed by Spring Authorization Server:

| Endpoint | Description |
|---|---|
| `GET /oauth2/authorize` | Start Authorization Code flow |
| `POST /oauth2/token` | Exchange code or credentials for tokens |
| `GET /oauth2/jwks` | Public RSA key (JSON Web Key Set) |
| `POST /oauth2/introspect` | Token introspection (validates opaque tokens) |
| `POST /oauth2/revoke` | Revoke token |
| `GET /userinfo` | OIDC UserInfo endpoint |
| `GET /.well-known/oauth-authorization-server` | OAuth2 server metadata |
| `GET /.well-known/openid-configuration` | OIDC discovery document |

---

## Getting a Token (Step by Step)

### Client Credentials (simpler — no browser needed)
```bash
# Get token
TOKEN=$(curl -s -X POST http://localhost:8092/oauth2/token \
  -u "api-client:api-secret" \
  -d "grant_type=client_credentials&scope=read write" \
  | jq -r '.access_token')

# Use token
curl http://localhost:8092/api/users -H "Authorization: Bearer $TOKEN"

# See your token's claims
curl http://localhost:8092/api/auth/info -H "Authorization: Bearer $TOKEN"
```

### Authorization Code + PKCE (requires browser)
1. Navigate to: `http://localhost:8092/oauth2/authorize?response_type=code&client_id=spa-client&redirect_uri=http://localhost:8092/login/oauth2/code/spa-client&scope=openid profile read&code_challenge=<CODE_CHALLENGE>&code_challenge_method=S256`
2. Log in with `alice` / `password`
3. Approve the consent screen
4. Exchange the code at `/oauth2/token` with your `code_verifier`

---

## Running the Application

```bash
cd 05-spring-security-advanced
mvn spring-boot:run
# Application starts on http://localhost:8092

# Pre-seeded users (DataInitializer.java):
# alice / password → ROLE_USER
# admin / password → ROLE_ADMIN
```

---

## Running the Tests

```bash
mvn test
```

Test classes:
- `UserControllerWebMvcTest.java` — `@WebMvcTest` with mock JWT tokens
- `SecurityIntegrationTest.java` — full context, real token exchange with `TestRestTemplate`

---

## Key Learning Points

| Concept | File to read |
|---|---|
| Authorization Server setup (clients, key, endpoints) | `config/AuthServerConfig.java` |
| PKCE client registration (`requireProofKey`) | `config/AuthServerConfig.java` — `spaClient` |
| Client Credentials client registration | `config/AuthServerConfig.java` — `apiClient` |
| JWT token customization (add roles, email) | `config/AuthServerConfig.java` — `jwtTokenCustomizer` |
| RSA key pair for JWT signing | `config/AuthServerConfig.java` — `jwkSource()` |
| Scope-based URL authorization | `config/ResourceServerConfig.java` |
| Multiple `@Order` security chains | `config/AuthServerConfig.java` + `ResourceServerConfig.java` |
| Custom JWT converter (merge scopes + roles) | `config/CustomJwtAuthenticationConverter.java` |
| JWT audit filter | `filter/JwtAuditFilter.java` |
