package com.corejava.patterns;

import java.util.*;
import java.util.function.Supplier;

/**
 * INTERVIEW TOPIC: Design Patterns — Creational + Structural + Behavioral
 *
 * Each pattern shows: intent, implementation, real-world Spring usage.
 */
public class DesignPatternsDemo {

    // =======================================================================
    // CREATIONAL PATTERNS
    // =======================================================================

    // -----------------------------------------------------------------------
    // 1. Singleton — one instance, global access point
    // -----------------------------------------------------------------------

    // BEST: Enum Singleton — thread-safe, serialization-safe, simplest
    public enum DatabaseConnection {
        INSTANCE;
        private final String url = "jdbc:h2:mem:test";
        public String getUrl() { return url; }
    }

    // Thread-safe lazy singleton with double-checked locking
    public static class LazySingleton {
        private static volatile LazySingleton instance; // volatile prevents instruction reordering

        private LazySingleton() {}

        public static LazySingleton getInstance() {
            if (instance == null) {                     // first check (no lock — fast path)
                synchronized (LazySingleton.class) {
                    if (instance == null) {             // second check (with lock — safe)
                        instance = new LazySingleton();
                    }
                }
            }
            return instance;
        }
    }

    // Spring: every @Bean with default scope (singleton) is a Singleton pattern
    // The Spring container IS the singleton registry

    // -----------------------------------------------------------------------
    // 2. Builder — step-by-step construction of complex objects
    // -----------------------------------------------------------------------
    public static class HttpRequest {
        private final String method;
        private final String url;
        private final Map<String, String> headers;
        private final String body;
        private final int timeoutSeconds;

        private HttpRequest(Builder builder) {
            this.method         = builder.method;
            this.url            = builder.url;
            this.headers        = Collections.unmodifiableMap(builder.headers);
            this.body           = builder.body;
            this.timeoutSeconds = builder.timeoutSeconds;
        }

        public static Builder builder(String method, String url) { return new Builder(method, url); }

        public static class Builder {
            private final String method;
            private final String url;
            private final Map<String, String> headers = new LinkedHashMap<>();
            private String body;
            private int timeoutSeconds = 30; // default

            private Builder(String method, String url) {
                this.method = method;
                this.url    = url;
            }

            public Builder header(String key, String value) { headers.put(key, value); return this; }
            public Builder body(String body)                 { this.body = body;        return this; }
            public Builder timeout(int seconds)              { this.timeoutSeconds = seconds; return this; }
            public HttpRequest build()                       { return new HttpRequest(this); }
        }
    }

    // Usage
    public HttpRequest buildRequest() {
        return HttpRequest.builder("POST", "https://api.example.com/orders")
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer token123")
                .body("{\"item\":\"widget\"}")
                .timeout(10)
                .build();
    }

    // -----------------------------------------------------------------------
    // 3. Factory Method — subclass decides which class to instantiate
    // -----------------------------------------------------------------------
    interface Notification {
        void send(String message, String recipient);
    }

    static class EmailNotification implements Notification {
        public void send(String message, String recipient) {
            System.out.println("Email to " + recipient + ": " + message);
        }
    }

    static class SmsNotification implements Notification {
        public void send(String message, String recipient) {
            System.out.println("SMS to " + recipient + ": " + message);
        }
    }

    static class PushNotification implements Notification {
        public void send(String message, String recipient) {
            System.out.println("Push to " + recipient + ": " + message);
        }
    }

    // Factory Method — encapsulates creation logic
    static class NotificationFactory {
        public static Notification create(String type) {
            return switch (type.toLowerCase()) {
                case "email" -> new EmailNotification();
                case "sms"   -> new SmsNotification();
                case "push"  -> new PushNotification();
                default      -> throw new IllegalArgumentException("Unknown type: " + type);
            };
        }
    }

    // Spring example: ApplicationContext.getBean() is a factory method

    // =======================================================================
    // STRUCTURAL PATTERNS
    // =======================================================================

    // -----------------------------------------------------------------------
    // 4. Adapter — convert one interface to another
    // -----------------------------------------------------------------------
    // Legacy payment API (different interface from what we want)
    static class LegacyPaymentProcessor {
        public boolean processPayment(String cardNumber, double totalAmount) {
            System.out.println("Legacy: processing " + totalAmount + " for " + cardNumber);
            return true;
        }
    }

    // Our target interface
    interface PaymentProcessor {
        boolean pay(double amount, String currency, String cardToken);
    }

    // Adapter — wraps legacy, exposes target interface
    static class LegacyPaymentAdapter implements PaymentProcessor {
        private final LegacyPaymentProcessor legacy = new LegacyPaymentProcessor();

        @Override
        public boolean pay(double amount, String currency, String cardToken) {
            // Translate: our interface → legacy interface
            return legacy.processPayment(cardToken, amount);
        }
    }

    // Spring example: HandlerAdapter adapts @Controller methods to DispatcherServlet

    // -----------------------------------------------------------------------
    // 5. Decorator — add behaviour without subclassing (wraps the interface)
    // -----------------------------------------------------------------------
    interface TextProcessor {
        String process(String text);
    }

    static class PlainTextProcessor implements TextProcessor {
        public String process(String text) { return text; }
    }

    static class UpperCaseDecorator implements TextProcessor {
        private final TextProcessor wrapped;
        UpperCaseDecorator(TextProcessor wrapped) { this.wrapped = wrapped; }

        @Override public String process(String text) {
            return wrapped.process(text).toUpperCase();
        }
    }

    static class TrimDecorator implements TextProcessor {
        private final TextProcessor wrapped;
        TrimDecorator(TextProcessor wrapped) { this.wrapped = wrapped; }

        @Override public String process(String text) {
            return wrapped.process(text.trim());
        }
    }

    // Stack decorators at runtime
    public TextProcessor buildPipeline() {
        return new UpperCaseDecorator(
                new TrimDecorator(
                        new PlainTextProcessor()));
    }
    // " hello world " → trim → "hello world" → upper → "HELLO WORLD"

    // Spring: @Transactional, @Cacheable, @Async ALL use AOP-based Decorator pattern

    // -----------------------------------------------------------------------
    // 6. Facade — simple interface over a complex subsystem
    // -----------------------------------------------------------------------
    static class InventoryService   { boolean checkStock(String sku, int qty) { return true; } }
    static class PricingService     { double getPrice(String sku) { return 9.99; } }
    static class ShippingService    { String calculateShipping(String address) { return "2 days"; } }
    static class EmailService       { void sendConfirmation(String email, String orderId) {} }

    // Facade — single, simple entry point for order placement
    static class OrderFacade {
        private final InventoryService inventory = new InventoryService();
        private final PricingService   pricing   = new PricingService();
        private final ShippingService  shipping  = new ShippingService();
        private final EmailService     email     = new EmailService();

        public String placeOrder(String sku, int qty, String address, String customerEmail) {
            if (!inventory.checkStock(sku, qty)) return "OUT_OF_STOCK";
            double price      = pricing.getPrice(sku) * qty;
            String eta        = shipping.calculateShipping(address);
            String orderId    = "ORD-" + System.currentTimeMillis();
            email.sendConfirmation(customerEmail, orderId);
            return orderId;
        }
    }

    // =======================================================================
    // BEHAVIORAL PATTERNS
    // =======================================================================

    // -----------------------------------------------------------------------
    // 7. Strategy — swap algorithms at runtime
    // -----------------------------------------------------------------------
    interface SortStrategy {
        void sort(int[] data);
    }

    static class BubbleSortStrategy implements SortStrategy {
        public void sort(int[] data) { System.out.println("Bubble sort"); }
    }

    static class QuickSortStrategy implements SortStrategy {
        public void sort(int[] data) { System.out.println("Quick sort"); }
    }

    static class Sorter {
        private SortStrategy strategy;

        public void setStrategy(SortStrategy strategy) { this.strategy = strategy; }
        public void sort(int[] data) { strategy.sort(data); }
    }

    // Lambda as Strategy (functional interface)
    public void strategiesAsLambdas() {
        List<String> names = new ArrayList<>(List.of("Charlie", "Alice", "Bob"));
        names.sort(String::compareTo);                          // natural order
        names.sort(Comparator.reverseOrder());                  // reverse
        names.sort(Comparator.comparingInt(String::length));    // by length
    }

    // Spring example: @Qualifier selects strategy implementation
    // Use Map<String, PaymentStrategy> to inject all implementations by bean name

    // -----------------------------------------------------------------------
    // 8. Observer — one-to-many event notification
    // -----------------------------------------------------------------------
    interface OrderEventListener {
        void onOrderPlaced(String orderId);
    }

    static class OrderEventPublisher {
        private final List<OrderEventListener> listeners = new ArrayList<>();

        public void subscribe(OrderEventListener listener) { listeners.add(listener); }
        public void unsubscribe(OrderEventListener listener) { listeners.remove(listener); }

        public void notifyListeners(String orderId) {
            listeners.forEach(l -> l.onOrderPlaced(orderId));
        }
    }

    // Spring: @EventListener / ApplicationEventPublisher IS the Observer pattern
    // @TransactionalEventListener — only fires after transaction commits

    // -----------------------------------------------------------------------
    // 9. Template Method — define algorithm skeleton, subclasses fill in steps
    // -----------------------------------------------------------------------
    abstract static class ReportGenerator {
        // Template method — final so subclasses can't change the algorithm
        public final String generate() {
            String header = generateHeader();
            String body   = generateBody();
            String footer = generateFooter();
            return header + "\n" + body + "\n" + footer;
        }

        // Hooks — subclasses override these steps
        protected abstract String generateBody();

        protected String generateHeader() { return "=== Report ==="; }   // default
        protected String generateFooter() { return "=== End ==="; }      // default
    }

    public static class HtmlReport extends ReportGenerator {
        @Override protected String generateBody()   { return "<html><body>data</body></html>"; }
        @Override protected String generateHeader() { return "<html><head></head>"; }
        @Override protected String generateFooter() { return "</html>"; }
    }

    public static class CsvReport extends ReportGenerator {
        @Override protected String generateBody() { return "col1,col2\nval1,val2"; }
        // Uses default header and footer
    }

    // Spring example: JdbcTemplate.execute(), RestTemplate.execute()

    // -----------------------------------------------------------------------
    // 10. Chain of Responsibility — pass request along a chain of handlers
    // -----------------------------------------------------------------------
    abstract static class RequestHandler {
        protected RequestHandler next;

        public RequestHandler setNext(RequestHandler next) {
            this.next = next;
            return next; // allows chaining: auth.setNext(rateLimit).setNext(cache)
        }

        public abstract String handle(String request);
    }

    static class AuthenticationHandler extends RequestHandler {
        @Override public String handle(String request) {
            if (!request.contains("token=valid")) return "401 Unauthorized";
            System.out.println("Auth: passed");
            return next != null ? next.handle(request) : "200 OK";
        }
    }

    static class RateLimitHandler extends RequestHandler {
        private int count = 0;
        @Override public String handle(String request) {
            if (++count > 100) return "429 Too Many Requests";
            System.out.println("RateLimit: passed");
            return next != null ? next.handle(request) : "200 OK";
        }
    }

    static class LoggingHandler extends RequestHandler {
        @Override public String handle(String request) {
            System.out.println("LOG: " + request);
            return next != null ? next.handle(request) : "200 OK";
        }
    }

    public String processRequest(String request) {
        RequestHandler auth      = new AuthenticationHandler();
        RequestHandler rateLimit = new RateLimitHandler();
        RequestHandler logging   = new LoggingHandler();

        auth.setNext(rateLimit).setNext(logging);
        return auth.handle(request);
    }

    // Spring: SecurityFilterChain is Chain of Responsibility
    //         HandlerInterceptor chain in Spring MVC

    // -----------------------------------------------------------------------
    // 11. Proxy — control access to another object
    // -----------------------------------------------------------------------
    interface ImageLoader {
        byte[] load(String path);
    }

    static class RealImageLoader implements ImageLoader {
        public byte[] load(String path) {
            System.out.println("Loading image from disk: " + path);
            return new byte[1024]; // expensive disk I/O
        }
    }

    // Virtual Proxy — lazy loading
    static class LazyImageProxy implements ImageLoader {
        private final String path;
        private byte[] cached;

        LazyImageProxy(String path) { this.path = path; }

        @Override public byte[] load(String path) {
            if (cached == null) {
                System.out.println("First access — delegating to real loader");
                cached = new RealImageLoader().load(path);
            }
            return cached;
        }
    }

    // Spring: @Transactional and @Cacheable create AOP proxies (JDK or CGLIB)
    // JDK Proxy — works only for interfaces (java.lang.reflect.Proxy)
    // CGLIB Proxy — works for classes (generates subclass at runtime)
    // Spring defaults to CGLIB for @Component classes since Spring Boot 2.0
}
