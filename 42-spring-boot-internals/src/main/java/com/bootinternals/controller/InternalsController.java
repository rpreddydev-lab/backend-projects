package com.bootinternals.controller;

import com.bootinternals.autoconfig.AppProperties;
import com.bootinternals.autoconfig.GreetingService;
import com.bootinternals.bpp.MonitoredMethodRegistry;
import com.bootinternals.bpp.TimingBeanPostProcessor;
import com.bootinternals.lifecycle.ApplicationEventDemo;
import com.bootinternals.lifecycle.SmartLifecycleBean;
import com.bootinternals.service.ProductService;
import com.bootinternals.web.GlobalExceptionHandler.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * InternalsController — HTTP endpoints that demonstrate every Spring Boot
 * internal concept in this project.
 *
 * Base path: /api/internals
 */
@RestController
@RequestMapping("/api/internals")
@RequiredArgsConstructor
public class InternalsController {

    private final GreetingService       greetingService;
    private final ProductService        productService;
    private final AppProperties         appProperties;
    private final MonitoredMethodRegistry monitoredRegistry;
    private final ApplicationEventDemo  eventDemo;
    private final SmartLifecycleBean    smartLifecycle;
    private final Environment           environment;

    @Value("${spring.application.name}")
    private String appName;

    // ------------------------------------------------------------------
    // Index
    // ------------------------------------------------------------------

    @GetMapping
    public Map<String, String> index() {
        Map<String, String> demos = new LinkedHashMap<>();
        demos.put("GET  /api/internals/greet/{name}",         "Auto-configuration + @ConfigurationProperties");
        demos.put("GET  /api/internals/bpp/timing",           "TimingBeanPostProcessor call counts");
        demos.put("GET  /api/internals/bpp/monitored",        "MonitoredMethodRegistry scan results");
        demos.put("POST /api/internals/product?name=X&price=Y","ProductService (timed by BPP proxy)");
        demos.put("GET  /api/internals/product/{id}",         "Find product (triggers timing proxy)");
        demos.put("GET  /api/internals/lifecycle",            "SmartLifecycle status");
        demos.put("POST /api/internals/event/{orderId}",      "Publish OrderCreatedEvent");
        demos.put("GET  /api/internals/properties",           "AppProperties + Environment");
        demos.put("GET  /api/internals/error/not-found",      "@ControllerAdvice ResourceNotFoundException");
        demos.put("GET  /api/internals/error/bad-arg",        "@ControllerAdvice IllegalArgumentException");
        return demos;
    }

    // ------------------------------------------------------------------
    // Auto-configuration + GreetingService
    // ------------------------------------------------------------------

    @GetMapping("/greet/{name}")
    public Map<String, Object> greet(@PathVariable String name) {
        return Map.of(
                "greeting", greetingService.greet(name),
                "note", "GreetingService created by GreetingAutoConfiguration " +
                        "(@ConditionalOnMissingBean — back-off if user provides own bean)"
        );
    }

    // ------------------------------------------------------------------
    // BeanPostProcessor — timing proxy
    // ------------------------------------------------------------------

    @GetMapping("/bpp/timing")
    public Map<String, Object> timingStats() {
        return Map.of(
                "callCounts", TimingBeanPostProcessor.CALL_COUNTS,
                "note", "Each ProductService method call increments a counter via JDK dynamic proxy"
        );
    }

    @GetMapping("/bpp/monitored")
    public Map<String, Object> monitoredMethods() {
        return Map.of(
                "methods", monitoredRegistry.getMonitoredMethods(),
                "note", "MonitoredMethodRegistry scanned all beans at startup for @Monitored methods"
        );
    }

    // ------------------------------------------------------------------
    // ProductService (wrapped by TimingBeanPostProcessor proxy)
    // ------------------------------------------------------------------

    @PostMapping("/product")
    public Map<String, Object> createProduct(@RequestParam String name,
                                             @RequestParam double price) {
        String result = productService.createProduct(name, price);
        return Map.of("product", result,
                "note", "Check console — TimingBeanPostProcessor logged the call duration");
    }

    @GetMapping("/product/{id}")
    public Map<String, Object> findProduct(@PathVariable Long id) {
        return Map.of("product", productService.findProduct(id));
    }

    @GetMapping("/products")
    public Map<String, Object> listProducts() {
        return Map.of("products", productService.listAll());
    }

    // ------------------------------------------------------------------
    // SmartLifecycle
    // ------------------------------------------------------------------

    @GetMapping("/lifecycle")
    public Map<String, Object> lifecycleStatus() {
        return Map.of(
                "smartLifecycleRunning", smartLifecycle.isRunning(),
                "phase", smartLifecycle.getPhase(),
                "note", "SmartLifecycleBean.start() was called automatically at startup (isAutoStartup=true)"
        );
    }

    // ------------------------------------------------------------------
    // Application Events
    // ------------------------------------------------------------------

    @PostMapping("/event/{orderId}")
    public Map<String, Object> publishEvent(@PathVariable String orderId) {
        eventDemo.publishOrderCreated(orderId);
        return Map.of(
                "published", true,
                "orderId", orderId,
                "note", "Check console — OrderCreatedEvent was published and received synchronously"
        );
    }

    // ------------------------------------------------------------------
    // Properties & Environment
    // ------------------------------------------------------------------

    @GetMapping("/properties")
    public Map<String, Object> properties() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("appName_from_@Value", appName);
        info.put("appProperties.name", appProperties.getName());
        info.put("appProperties.maxRetry", appProperties.getMaxRetry());
        info.put("appProperties.greeting.prefix", appProperties.getGreeting().getPrefix());
        info.put("activeProfiles", environment.getActiveProfiles().length == 0
                ? new String[]{"default"} : environment.getActiveProfiles());
        info.put("javaVersion", environment.getProperty("java.version"));
        return info;
    }

    // ------------------------------------------------------------------
    // GlobalExceptionHandler demos
    // ------------------------------------------------------------------

    @GetMapping("/error/not-found")
    public void triggerNotFound() {
        throw new ResourceNotFoundException("Demo resource with id=42 not found");
    }

    @GetMapping("/error/bad-arg")
    public void triggerBadArg() {
        throw new IllegalArgumentException("Demo: 'price' must be positive");
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "app", appName);
    }
}
