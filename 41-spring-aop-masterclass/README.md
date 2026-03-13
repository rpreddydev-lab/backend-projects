# 41 — Spring AOP Masterclass

## What Is This Project?

A comprehensive reference for **Spring AOP (Aspect-Oriented Programming)** — covering writing custom `@Aspect` classes, all five advice types, pointcut expressions, JDK dynamic proxy vs CGLIB, and real-world use cases: logging, auditing, performance monitoring, security, and retry.

**Port:** `8113` | **Java:** 21 | **Spring Boot:** 3.2.3

---

## Topics to Cover

### 1. AOP Core Concepts
- What problem does AOP solve — cross-cutting concerns without scattering code
- Key terminology: `Aspect`, `Advice`, `JoinPoint`, `Pointcut`, `Weaving`, `Target`, `Proxy`
- Spring AOP vs AspectJ — proxy-based vs bytecode weaving
- `@EnableAspectJAutoProxy` — when needed, when auto-configured by Spring Boot

### 2. The Five Advice Types
- `@Before` — runs before the join point; can't stop execution (use `@Around` for that)
- `@After` — runs after the join point whether it succeeds or throws
- `@AfterReturning` — runs only on successful return; can access the return value via `returning`
- `@AfterThrowing` — runs only when an exception is thrown; can access exception via `throwing`
- `@Around` — wraps the join point; calls `ProceedingJoinPoint.proceed()` to continue; most powerful and most used

### 3. Pointcut Expressions
- `execution(* com.example.service.*.*(..))` — all methods in service package
- `execution(public * *(..))` — all public methods
- `execution(* *..*Service.*(..))` — all methods in any class ending with Service
- `@annotation(com.example.annotation.Audited)` — methods annotated with custom annotation
- `@within(org.springframework.stereotype.Service)` — all methods in `@Service` beans
- `within(com.example.service.*)` — all join points within a package
- `args(String, ..)` — methods with first arg String
- `bean(orderService)` — methods on a specific bean
- Combining with `&&`, `||`, `!`
- Named pointcuts with `@Pointcut` — reuse across multiple advices

### 4. JoinPoint and ProceedingJoinPoint
- `JoinPoint.getSignature()` — method name, declaring type
- `JoinPoint.getArgs()` — runtime argument values
- `JoinPoint.getTarget()` — the actual target object
- `ProceedingJoinPoint.proceed()` — continue method execution
- `ProceedingJoinPoint.proceed(newArgs)` — modify arguments before proceeding

### 5. JDK Dynamic Proxy vs CGLIB
- JDK proxy — only works when the bean implements an interface; creates `Proxy.newProxyInstance()`
- CGLIB proxy — subclasses the target class; used when no interface; default in Spring Boot
- `proxyTargetClass = true` — force CGLIB even when interface exists
- Why `final` classes and `final` methods cannot be advised with CGLIB
- Self-invocation bypass — `this.method()` skips the proxy entirely; solutions: inject self, restructure

### 6. Real-World Aspect Implementations
- **Logging Aspect** — log method entry/exit, arguments, return value, execution time for all `@Service` methods
- **Audit Aspect** — persist who called what when for methods annotated with `@Audited`
- **Performance Monitoring Aspect** — record method execution time as Micrometer metrics
- **Security Aspect** — check permissions before method execution based on custom `@RequiresRole` annotation
- **Retry Aspect** — retry on specific exceptions (manual implementation before using `@Retryable`)
- **Exception Translation Aspect** — catch infrastructure exceptions, wrap in domain exceptions

### 7. Custom Annotation-Driven Aspects
- Creating a custom annotation (`@Audited`, `@RateLimit`, `@RequiresRole`)
- Writing an aspect triggered by that annotation using `@annotation()` pointcut
- Passing annotation attributes into the aspect via `@annotation(myAnnotation)` binding

### 8. Ordering Multiple Aspects
- `@Order(n)` on aspect class — lower number = higher priority (runs first on the way in, last on the way out)
- `Ordered` interface alternative
- Default ordering when `@Order` is absent — undefined, don't rely on it

### 9. Testing Aspects
- Testing the **aspect in isolation** — verify advice logic without Spring context
- Testing the **advised bean** — `@SpringBootTest` / `@ExtendWith(SpringExtension)` to verify proxy behaviour
- Verifying `@AfterThrowing` is invoked on exceptions
- Asserting metrics are recorded after `@Around` advice

---

## Running the Project

```bash
cd 41-spring-aop-masterclass
mvn spring-boot:run
# H2 console: http://localhost:8113/h2-console
```
