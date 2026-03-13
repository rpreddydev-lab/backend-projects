package com.designpatterns.controller;

import com.designpatterns.builder.OrderRequest;
import com.designpatterns.chain.*;
import com.designpatterns.command.*;
import com.designpatterns.decorator.*;
import com.designpatterns.factory.NotificationFactory;
import com.designpatterns.observer.OrderEventPublisher;
import com.designpatterns.strategy.PaymentContext;
import com.designpatterns.template.CsvReportGenerator;
import com.designpatterns.template.PdfReportGenerator;
import com.designpatterns.proxy.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Demo controller — one endpoint per pattern category.
 */
@RestController
@RequestMapping("/api/patterns")
@RequiredArgsConstructor
public class PatternsController {

    private final PaymentContext paymentContext;
    private final NotificationFactory notificationFactory;
    private final OrderEventPublisher orderEventPublisher;
    private final PdfReportGenerator pdfReport;
    private final CsvReportGenerator csvReport;
    private final UserService userService;

    /* ------------------------------------------------------------------ */
    /* Strategy                                                            */
    /* ------------------------------------------------------------------ */

    @GetMapping("/strategy/payment-types")
    public ResponseEntity<List<String>> paymentTypes() {
        return ResponseEntity.ok(paymentContext.availablePaymentTypes());
    }

    @PostMapping("/strategy/pay")
    public ResponseEntity<String> pay(@RequestParam String type,
                                      @RequestParam BigDecimal amount,
                                      @RequestParam(defaultValue = "USD") String currency) {
        return ResponseEntity.ok(paymentContext.pay(type, amount, currency));
    }

    /* ------------------------------------------------------------------ */
    /* Factory Method                                                      */
    /* ------------------------------------------------------------------ */

    @PostMapping("/factory/notify")
    public ResponseEntity<String> notify(@RequestParam String type,
                                         @RequestParam String recipient,
                                         @RequestParam String message) {
        return ResponseEntity.ok(notificationFactory.create(type).send(recipient, message));
    }

    /* ------------------------------------------------------------------ */
    /* Builder                                                             */
    /* ------------------------------------------------------------------ */

    @PostMapping("/builder/order")
    public ResponseEntity<String> buildOrder(@RequestParam String customerId,
                                             @RequestParam List<String> items,
                                             @RequestParam BigDecimal total,
                                             @RequestParam(defaultValue = "false") boolean express) {
        OrderRequest.Builder b = OrderRequest.builder()
                .customerId(customerId)
                .totalAmount(total);
        items.forEach(b::addItem);
        if (express) b.express();
        OrderRequest order = b.build();
        return ResponseEntity.ok(order.toString());
    }

    /* ------------------------------------------------------------------ */
    /* Observer                                                            */
    /* ------------------------------------------------------------------ */

    @GetMapping("/observer/listeners")
    public ResponseEntity<List<String>> listeners() {
        return ResponseEntity.ok(orderEventPublisher.getListeners());
    }

    @PostMapping("/observer/place-order")
    public ResponseEntity<String> placeOrder(@RequestParam String orderId,
                                             @RequestParam String customerId,
                                             @RequestParam double amount) {
        orderEventPublisher.placeOrder(orderId, customerId, amount);
        return ResponseEntity.ok("Order published to " + orderEventPublisher.getListeners().size() + " listeners");
    }

    /* ------------------------------------------------------------------ */
    /* Decorator                                                           */
    /* ------------------------------------------------------------------ */

    @GetMapping("/decorator/coffee")
    public ResponseEntity<Map<String, Object>> coffee(@RequestParam(defaultValue = "") String extras) {
        Coffee coffee = new SimpleCoffee();
        for (String extra : extras.split(",")) {
            coffee = switch (extra.trim().toLowerCase()) {
                case "milk"    -> new MilkDecorator(coffee);
                case "sugar"   -> new SugarDecorator(coffee);
                case "vanilla" -> new VanillaDecorator(coffee);
                default        -> coffee;
            };
        }
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("description", coffee.getDescription());
        result.put("cost", coffee.getCost());
        return ResponseEntity.ok(result);
    }

    /* ------------------------------------------------------------------ */
    /* Template Method                                                     */
    /* ------------------------------------------------------------------ */

    @GetMapping("/template/report")
    public ResponseEntity<String> report(@RequestParam String name,
                                         @RequestParam(defaultValue = "PDF") String format) {
        String output = "PDF".equalsIgnoreCase(format) ? pdfReport.generate(name) : csvReport.generate(name);
        return ResponseEntity.ok(output);
    }

    /* ------------------------------------------------------------------ */
    /* Command                                                             */
    /* ------------------------------------------------------------------ */

    @PostMapping("/command/document")
    public ResponseEntity<Map<String, Object>> document(@RequestParam List<String> lines,
                                                         @RequestParam(defaultValue = "false") boolean undoLast) {
        List<String> doc = new ArrayList<>();
        CommandInvoker invoker = new CommandInvoker();
        for (String line : lines) {
            invoker.executeCommand(new TextCommands.AppendCommand(doc, line));
        }
        if (undoLast) invoker.undoLast();
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("document",    doc);
        result.put("historySize", invoker.historySize());
        return ResponseEntity.ok(result);
    }

    /* ------------------------------------------------------------------ */
    /* Chain of Responsibility                                             */
    /* ------------------------------------------------------------------ */

    @GetMapping("/chain/validate")
    public ResponseEntity<String> validate(@RequestParam String input) {
        NullCheckHandler nullCheck = new NullCheckHandler();
        LengthCheckHandler lengthCheck = new LengthCheckHandler();
        SqlInjectionCheckHandler sqlCheck = new SqlInjectionCheckHandler();
        nullCheck.setNext(lengthCheck);
        lengthCheck.setNext(sqlCheck);
        return ResponseEntity.ok(nullCheck.handle(input));
    }

    /* ------------------------------------------------------------------ */
    /* Proxy (AOP)                                                         */
    /* ------------------------------------------------------------------ */

    @PostMapping("/proxy/user")
    public ResponseEntity<String> createUser(@RequestParam String name,
                                              @RequestParam String email) {
        return ResponseEntity.ok(userService.createUser(name, email));
    }

    @GetMapping("/proxy/user/{id}")
    public ResponseEntity<String> getUser(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUser(id));
    }
}
