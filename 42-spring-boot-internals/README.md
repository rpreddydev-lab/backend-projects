# 42 — Spring Boot Internals

## What Is This Project?

A deep-dive into **how Spring Boot works under the hood** — auto-configuration mechanics, `BeanPostProcessor`, `ApplicationContext` lifecycle, `DispatcherServlet` request processing pipeline, custom starter creation, and the `@Conditional` family. This is the knowledge that separates senior engineers from the rest in interviews.

**Port:** `8114` | **Java:** 21 | **Spring Boot:** 3.2.3

---

## Topics to Cover

### 1. @SpringBootApplication Unpacked
- `@SpringBootApplication` = `@SpringBootConfiguration` + `@EnableAutoConfiguration` + `@ComponentScan`
- `@SpringBootConfiguration` extends `@Configuration` — marks it as a bean source
- `@ComponentScan` — base package defaults to the package of the annotated class
- `@EnableAutoConfiguration` — triggers the auto-configuration mechanism

### 2. Auto-Configuration Mechanism
- `spring.factories` (pre Boot 2.7) vs `AutoConfiguration.imports` (Boot 2.7+) in `META-INF/spring/`
- How `AutoConfigurationImportSelector` reads the file and loads candidates
- `@AutoConfiguration` annotation — marks auto-configuration classes (Boot 3+)
- Order control: `@AutoConfigureBefore`, `@AutoConfigureAfter`, `@AutoConfigureOrder`
- Excluding auto-configurations: `@SpringBootApplication(exclude = ...)` and `spring.autoconfigure.exclude`

### 3. @Conditional Family
- `@ConditionalOnClass` — bean created only if class is on the classpath
- `@ConditionalOnMissingClass` — bean created only if class is NOT on the classpath
- `@ConditionalOnBean` — bean created only if another bean exists in context
- `@ConditionalOnMissingBean` — the key pattern: "register default if no user-defined bean"
- `@ConditionalOnProperty` — bean created based on a property value
- `@ConditionalOnExpression` — SpEL-based condition
- `@ConditionalOnWebApplication` / `@ConditionalOnNotWebApplication`
- `@ConditionalOnResource` — based on classpath resource presence
- Writing a custom `Condition` by implementing the `Condition` interface

### 4. Building a Custom Spring Boot Starter
- Three-module structure: `autoconfigure`, `starter` (pom-only), demo app
- Writing the auto-configuration class
- Registering it in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
- `@ConfigurationProperties` with `@EnableConfigurationProperties` for type-safe config
- Providing IDE completion metadata via `spring-boot-configuration-processor`

### 5. Bean Lifecycle & ApplicationContext
- Bean lifecycle phases: instantiation → populate properties → `BeanNameAware` → `BeanFactoryAware` → `ApplicationContextAware` → `@PostConstruct` / `InitializingBean.afterPropertiesSet()` → bean ready → `@PreDestroy` / `DisposableBean.destroy()`
- `BeanPostProcessor` — `postProcessBeforeInitialization()` and `postProcessAfterInitialization()` — wraps beans (how `@Transactional` and `@Async` create proxies)
- `BeanFactoryPostProcessor` — modifies bean *definitions* before any beans are instantiated
- `ApplicationContextAware` — injecting the context into a bean
- `@PostConstruct` vs `InitializingBean.afterPropertiesSet()` — which runs first
- `ApplicationContext` refresh lifecycle: `prepareContext` → `refreshContext` → event publishing

### 6. Spring Bean Scopes
- `singleton` (default) — one instance per `ApplicationContext`
- `prototype` — new instance per `getBean()` call; Spring doesn't manage destruction
- `request`, `session`, `application` — web-aware scopes
- Injecting a `prototype` into a `singleton` — the stale proxy problem; solution: `@Lookup` or `ObjectProvider`

### 7. DispatcherServlet Request Processing Pipeline
- `HttpServletRequest` → `DispatcherServlet.doDispatch()`
- `HandlerMapping` — maps request URL to handler (controller method); `RequestMappingHandlerMapping` is the primary one
- `HandlerAdapter` — invokes the handler; `RequestMappingHandlerAdapter` handles `@RequestMapping` methods
- `HandlerMethodArgumentResolver` — resolves `@RequestBody`, `@PathVariable`, `@RequestParam`, `@RequestHeader`, `Principal`, etc.
- `HttpMessageConverter` — converts between HTTP body and Java objects; `MappingJackson2HttpMessageConverter` for JSON
- `HandlerExceptionResolver` — maps exceptions to responses; `ExceptionHandlerExceptionResolver` handles `@ExceptionHandler`
- `ViewResolver` (MVC only) — resolves logical view name to View
- The full chain: request → `HandlerMapping` → interceptors (`preHandle`) → `HandlerAdapter` → argument resolvers → controller method → return value handlers → message converters → interceptors (`postHandle`) → `afterCompletion`

### 8. @Configuration and Proxy Behaviour
- `@Configuration` classes are CGLIB-proxied — calling `@Bean` methods from within the class returns the singleton
- `@Configuration(proxyBeanMethods = false)` — lite mode, no CGLIB proxy, `@Bean` methods behave like factory methods
- `@Component` with `@Bean` — same as lite mode; inter-bean calls create new instances

### 9. ApplicationEvent and ApplicationListener
- `ApplicationEvent` hierarchy — `ContextRefreshedEvent`, `ContextStartedEvent`, `ContextClosedEvent`, `ApplicationReadyEvent`
- `@EventListener` vs implementing `ApplicationListener<E>`
- `SmartApplicationListener` — for ordered, filtered listeners
- Publishing custom events with `ApplicationEventPublisher`

---

## Running the Project

```bash
cd 42-spring-boot-internals
mvn spring-boot:run
# Actuator: http://localhost:8114/actuator
# H2 console: http://localhost:8114/h2-console
```
