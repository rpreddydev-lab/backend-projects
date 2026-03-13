package com.corejava.solid;

import java.util.*;

/**
 * INTERVIEW TOPIC: SOLID Principles
 *
 * Each section demonstrates one principle with a BAD (violating) and
 * GOOD (conforming) example, using Spring-style classes where applicable.
 */
public class SolidPrinciplesDemo {

    // =======================================================================
    // S — Single Responsibility Principle (SRP)
    // =======================================================================
    // "A class should have only ONE reason to change."

    // BAD: UserService handles user logic, email sending, AND reporting
    static class UserServiceBad {
        public void createUser(String name, String email) {
            // 1. Save user to DB
            System.out.println("Saving user: " + name);
            // 2. Send welcome email — DIFFERENT responsibility
            System.out.println("Sending email to: " + email);
            // 3. Log to report — YET ANOTHER responsibility
            System.out.println("Adding to report: " + name);
        }
        // 3 reasons to change: business rules, email format, report format
    }

    // GOOD: separate classes, each with one responsibility
    static class UserService {
        private final UserRepository userRepo;
        private final EmailService emailService;
        private final UserAuditService auditService;

        UserService(UserRepository userRepo, EmailService emailService, UserAuditService auditService) {
            this.userRepo = userRepo;
            this.emailService = emailService;
            this.auditService = auditService;
        }

        public void createUser(String name, String email) {
            userRepo.save(new User(name, email));
            emailService.sendWelcome(email);
            auditService.record("USER_CREATED", name);
        }
    }

    // =======================================================================
    // O — Open/Closed Principle (OCP)
    // =======================================================================
    // "Software entities should be OPEN for extension, CLOSED for modification."

    // BAD: adding a new shape requires modifying the existing class
    static class AreaCalculatorBad {
        public double calculate(Object shape) {
            if (shape instanceof CircleShape c) return Math.PI * c.radius * c.radius;
            if (shape instanceof RectangleShape r) return r.width * r.height;
            // Adding TriangleShape requires MODIFYING this method — violates OCP
            return 0;
        }
    }

    // GOOD: define abstraction, extend without modifying
    interface AreaCalculable { double area(); }

    record CircleShape(double radius)               implements AreaCalculable {
        public double area() { return Math.PI * radius * radius; }
    }
    record RectangleShape(double width, double height) implements AreaCalculable {
        public double area() { return width * height; }
    }
    record TriangleShape(double base, double height)   implements AreaCalculable {
        public double area() { return 0.5 * base * height; }
    }

    // Calculator never changes — just call shape.area()
    static class AreaCalculator {
        public double calculate(AreaCalculable shape) { return shape.area(); }
    }

    // Spring example: Strategy pattern implements OCP
    interface PaymentGateway {
        void charge(double amount, String currency);
    }
    static class StripeGateway implements PaymentGateway {
        public void charge(double amount, String currency) { System.out.println("Stripe: " + amount + currency); }
    }
    static class PaypalGateway implements PaymentGateway {
        public void charge(double amount, String currency) { System.out.println("PayPal: " + amount + currency); }
    }
    // New gateway → add class, NEVER touch PaymentProcessor
    static class PaymentProcessor {
        private final PaymentGateway gateway;
        PaymentProcessor(PaymentGateway gateway) { this.gateway = gateway; }
        public void process(double amount) { gateway.charge(amount, "USD"); }
    }

    // =======================================================================
    // L — Liskov Substitution Principle (LSP)
    // =======================================================================
    // "Subtypes must be substitutable for their base types without altering program correctness."

    // BAD: Penguin CAN'T fly, but extends FlyingBird → LSP violation
    static class FlyingBird {
        public void fly() { System.out.println("Flying!"); }
    }
    static class PenguinBad extends FlyingBird {
        @Override
        public void fly() { throw new UnsupportedOperationException("Penguins can't fly!"); }
        // Breaking caller expectation → LSP violated
    }

    // GOOD: model the hierarchy correctly
    interface Bird { void eat(); }
    interface Flyable { void fly(); }

    static class Sparrow implements Bird, Flyable {
        public void eat() { System.out.println("Sparrow eating"); }
        public void fly() { System.out.println("Sparrow flying"); }
    }
    static class PenguinGood implements Bird {
        public void eat()  { System.out.println("Penguin eating"); }
        public void swim() { System.out.println("Penguin swimming"); }
        // No fly() — penguins don't fly, not in the contract
    }

    // Spring example: any JpaRepository<T,ID> implementation is substitutable
    // (SimpleJpaRepository, test doubles, in-memory fakes all work interchangeably)

    // =======================================================================
    // I — Interface Segregation Principle (ISP)
    // =======================================================================
    // "Clients should not be forced to depend on interfaces they don't use."

    // BAD: one fat interface forces all implementors to implement all methods
    interface MultifunctionDeviceBad {
        void print();
        void scan();
        void fax();
        void copy();
    }
    // A simple printer must implement scan/fax/copy with UnsupportedOperationException — bad!

    // GOOD: small, cohesive interfaces
    interface Printable2  { void print(); }
    interface Scannable   { void scan(); }
    interface Faxable     { void fax(); }

    static class SimplePrinter implements Printable2 {
        public void print() { System.out.println("Printing..."); }
        // No fax/scan forced — SimplePrinter only knows how to print
    }
    static class OfficeDevice implements Printable2, Scannable, Faxable {
        public void print() { System.out.println("Printing..."); }
        public void scan()  { System.out.println("Scanning..."); }
        public void fax()   { System.out.println("Faxing..."); }
    }

    // Spring example: Spring Data's repository hierarchy
    // Repository → CrudRepository → PagingAndSortingRepository → JpaRepository
    // Use the SMALLEST interface you need (don't inject JpaRepository if only findById is used)

    // =======================================================================
    // D — Dependency Inversion Principle (DIP)
    // =======================================================================
    // "High-level modules should not depend on low-level modules. Both should depend on abstractions."

    // BAD: OrderService directly depends on MySqlOrderRepository (concrete class)
    static class MySqlOrderRepository {
        public void save(String order) { System.out.println("MySQL save: " + order); }
    }
    static class OrderServiceBad {
        private MySqlOrderRepository repository = new MySqlOrderRepository(); // hardcoded!
        public void placeOrder(String order) { repository.save(order); }
        // Switching to MongoDB requires changing OrderService — DIP violated
    }

    // GOOD: OrderService depends on abstraction (OrderRepository interface)
    interface OrderRepository {
        void save(String order);
    }
    static class MySqlOrderRepo implements OrderRepository {
        public void save(String order) { System.out.println("MySQL: " + order); }
    }
    static class MongoOrderRepo implements OrderRepository {
        public void save(String order) { System.out.println("Mongo: " + order); }
    }

    static class OrderService {
        private final OrderRepository repository; // depends on ABSTRACTION

        // Spring injects the right implementation via @Autowired / constructor injection
        OrderService(OrderRepository repository) { this.repository = repository; }

        public void placeOrder(String order) { repository.save(order); }
        // Switch from MySQL to Mongo → change only @Bean config, not OrderService
    }

    // -----------------------------------------------------------------------
    // Helper stubs
    // -----------------------------------------------------------------------
    record User(String name, String email) {}
    interface UserRepository { void save(User user); }
    interface EmailService   { void sendWelcome(String email); }
    interface UserAuditService { void record(String event, String user); }
}
