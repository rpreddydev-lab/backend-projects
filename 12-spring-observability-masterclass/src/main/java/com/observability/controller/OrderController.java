package com.observability.controller;

import com.observability.entity.Order;
import com.observability.service.OrderService;
import io.micrometer.core.annotation.Timed;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Order controller.
 *
 * Demonstrates:
 * - @Timed: measures HTTP endpoint response times, exposes as a Micrometer timer
 * - Tracing context propagates automatically through RestTemplate/WebClient
 *   when using micrometer-tracing-bridge-brave (Brave/Zipkin)
 */
@RestController
@RequestMapping("/api/orders")
@Timed(value = "http.orders", description = "Order endpoint response times")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public List<Order> getAllOrders(@RequestParam(required = false) Order.Status status) {
        return status != null ? orderService.findByStatus(status) : orderService.findAll();
    }

    @GetMapping("/{id}")
    public Order getOrder(@PathVariable Long id) {
        return orderService.findById(id);
    }

    @PostMapping
    public ResponseEntity<Order> createOrder(@RequestBody CreateOrderRequest req) {
        Order order = orderService.create(req.product(), req.quantity(), req.amount(), req.customerId());
        return ResponseEntity.status(HttpStatus.CREATED).body(order);
    }

    @PostMapping("/{id}/process")
    public Order processOrder(@PathVariable Long id) {
        return orderService.process(id);
    }

    @PostMapping("/{id}/complete")
    public Order completeOrder(@PathVariable Long id) {
        return orderService.complete(id);
    }

    @PostMapping("/{id}/cancel")
    public Order cancelOrder(@PathVariable Long id) {
        return orderService.cancel(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOrder(@PathVariable Long id) {
        orderService.delete(id);
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        List<Order> all = orderService.findAll();
        long pending = all.stream().filter(o -> o.getStatus() == Order.Status.PENDING).count();
        long processing = all.stream().filter(o -> o.getStatus() == Order.Status.PROCESSING).count();
        long completed = all.stream().filter(o -> o.getStatus() == Order.Status.COMPLETED).count();
        double totalRevenue = all.stream()
                .filter(o -> o.getStatus() == Order.Status.COMPLETED)
                .mapToDouble(Order::getAmount).sum();
        return Map.of(
                "total", all.size(),
                "pending", pending,
                "processing", processing,
                "completed", completed,
                "totalRevenue", totalRevenue
        );
    }

    public record CreateOrderRequest(
            @NotBlank String product,
            @Positive Integer quantity,
            @Positive Double amount,
            @NotBlank String customerId
    ) {}
}
