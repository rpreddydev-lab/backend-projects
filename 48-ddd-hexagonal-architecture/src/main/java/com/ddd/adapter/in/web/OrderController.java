package com.ddd.adapter.in.web;

import com.ddd.domain.model.Money;
import com.ddd.domain.model.Order;
import com.ddd.domain.model.OrderItem;
import com.ddd.domain.port.in.OrderUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Inbound Adapter: REST controller for the Order use case.
 *
 * <p>In Hexagonal Architecture, this is a "Primary" (Driver) adapter.
 * It translates HTTP requests into use case calls and maps results back to responses.
 * It depends on the port (OrderUseCase), not on any domain class directly.</p>
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Slf4j
public class OrderController {

    private final OrderUseCase orderUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse createOrder(@RequestParam String customerId) {
        Order order = orderUseCase.createOrder(customerId);
        return OrderResponse.from(order);
    }

    @GetMapping("/{id}")
    public OrderResponse getOrder(@PathVariable Long id) {
        return orderUseCase.findById(id)
               .map(OrderResponse::from)
               .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + id));
    }

    @GetMapping
    public List<OrderResponse> getAllOrders() {
        return orderUseCase.findAll().stream().map(OrderResponse::from).toList();
    }

    @GetMapping("/customer/{customerId}")
    public List<OrderResponse> getOrdersByCustomer(@PathVariable String customerId) {
        return orderUseCase.findByCustomerId(customerId).stream().map(OrderResponse::from).toList();
    }

    @PostMapping("/{id}/items")
    public OrderResponse addItem(@PathVariable Long id, @Valid @RequestBody AddItemRequest req) {
        OrderItem item = OrderItem.of(req.productId(), req.productName(), req.quantity(),
                Money.of(req.unitPrice(), req.currency()));
        return OrderResponse.from(orderUseCase.addItem(id, item));
    }

    @PostMapping("/{id}/confirm")
    public OrderResponse confirmOrder(@PathVariable Long id) {
        return handle(id, () -> OrderResponse.from(orderUseCase.confirmOrder(id)));
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancelOrder(@PathVariable Long id,
                                     @RequestParam(defaultValue = "Cancelled by customer") String reason) {
        return handle(id, () -> OrderResponse.from(orderUseCase.cancelOrder(id, reason)));
    }

    @PostMapping("/{id}/ship")
    public OrderResponse shipOrder(@PathVariable Long id) {
        return handle(id, () -> OrderResponse.from(orderUseCase.shipOrder(id)));
    }

    @PostMapping("/{id}/deliver")
    public OrderResponse deliverOrder(@PathVariable Long id) {
        return handle(id, () -> OrderResponse.from(orderUseCase.deliverOrder(id)));
    }

    // Architecture info endpoint
    @GetMapping("/architecture")
    public Map<String, Object> architectureOverview() {
        return Map.of(
            "pattern",       "Hexagonal Architecture (Ports & Adapters)",
            "domain",        "Pure Java: Order aggregate, OrderItem, Money, CustomerId, OrderStatus, domain events",
            "ports_in",      "OrderUseCase — what the app can do",
            "ports_out",     "OrderRepository, DomainEventPublisher — what the app needs",
            "adapters_in",   "OrderController (REST) — translates HTTP → use case calls",
            "adapters_out",  "OrderPersistenceAdapter (JPA), SpringDomainEventPublisher (ApplicationEvents)",
            "application",   "OrderService — thin orchestrator, no business logic",
            "benefit",       "Domain layer has zero Spring/JPA dependencies. Easily testable in isolation."
        );
    }

    private OrderResponse handle(Long id, java.util.function.Supplier<OrderResponse> action) {
        try {
            return action.get();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage());
        }
    }
}
