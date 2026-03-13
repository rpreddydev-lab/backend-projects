package com.aop.controller;

import com.aop.aspect.UserContext;
import com.aop.domain.Order;
import com.aop.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST CRUD controller for Order.
 *
 * Pass  X-Username  and  X-Role  headers to simulate authenticated requests.
 * e.g.  curl -H "X-Role: ADMIN" DELETE /api/orders/1/cancel
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    // ------------------------------------------------------------------
    // Create
    // ------------------------------------------------------------------

    @PostMapping
    public ResponseEntity<Order> createOrder(
            @RequestBody Order order,
            @RequestHeader(value = "X-Username", defaultValue = "user1") String username,
            @RequestHeader(value = "X-Role",     defaultValue = "USER")  String role) {

        try {
            UserContext.setUser(username, role);
            Order saved = orderService.createOrder(order);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } finally {
            UserContext.clear();
        }
    }

    // ------------------------------------------------------------------
    // Read
    // ------------------------------------------------------------------

    @GetMapping
    public List<Order> getAllOrders() {
        return orderService.getAllOrders();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrderById(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(orderService.getOrderById(id));
        } catch (OrderService.OrderNotFoundException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/customer/{email}")
    public List<Order> getOrdersByCustomer(@PathVariable String email) {
        return orderService.getOrdersByCustomer(email);
    }

    // ------------------------------------------------------------------
    // Cancel (ADMIN only)
    // ------------------------------------------------------------------

    @DeleteMapping("/{id}/cancel")
    public ResponseEntity<?> cancelOrder(
            @PathVariable Long id,
            @RequestHeader(value = "X-Username", defaultValue = "user1") String username,
            @RequestHeader(value = "X-Role",     defaultValue = "USER")  String role) {

        try {
            UserContext.setUser(username, role);
            Order cancelled = orderService.cancelOrder(id);
            return ResponseEntity.ok(cancelled);
        } catch (OrderService.OrderNotFoundException ex) {
            return ResponseEntity.notFound().build();
        } catch (Exception ex) {
            return ResponseEntity
                    .status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", ex.getMessage()));
        } finally {
            UserContext.clear();
        }
    }
}
