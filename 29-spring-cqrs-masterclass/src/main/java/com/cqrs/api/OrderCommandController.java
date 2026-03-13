package com.cqrs.api;

import com.cqrs.api.dto.PlaceOrderRequest;
import com.cqrs.api.dto.ShipOrderRequest;
import com.cqrs.application.command.*;
import com.cqrs.cqrs.CommandBus;
import com.cqrs.domain.model.OrderItem;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * OrderCommandController — the WRITE side of the CQRS API.
 *
 * All endpoints here change state. They:
 *   1. Accept a request body (the "command data")
 *   2. Construct a typed Command object
 *   3. Dispatch through the CommandBus
 *   4. Return 202 Accepted (no read-back needed — queries do that)
 *
 * Separation principle: this controller never reads the read model.
 * The command side trusts that projections will update asynchronously.
 */
@RestController
@RequestMapping("/commands/orders")
public class OrderCommandController {

    private final CommandBus commandBus;

    public OrderCommandController(CommandBus commandBus) {
        this.commandBus = commandBus;
    }

    /** POST /commands/orders — place a new order */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
        String orderId = UUID.randomUUID().toString();

        List<OrderItem> items = request.getItems().stream()
                .map(dto -> new OrderItem(dto.getProductId(), dto.getProductName(),
                                          dto.getQuantity(), dto.getUnitPrice()))
                .toList();

        commandBus.dispatch(new PlaceOrderCommand(
                orderId, request.getCustomerId(), request.getCustomerEmail(), items));

        return Map.of("orderId", orderId, "status", "PENDING");
    }

    /** POST /commands/orders/{id}/confirm — confirm a pending order */
    @PostMapping("/{id}/confirm")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> confirmOrder(@PathVariable String id) {
        commandBus.dispatch(new ConfirmOrderCommand(id));
        return Map.of("orderId", id, "status", "CONFIRMED");
    }

    /** POST /commands/orders/{id}/ship — ship a confirmed order */
    @PostMapping("/{id}/ship")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> shipOrder(@PathVariable String id,
                                          @Valid @RequestBody ShipOrderRequest request) {
        commandBus.dispatch(new ShipOrderCommand(id, request.getTrackingNumber()));
        return Map.of("orderId", id, "trackingNumber", request.getTrackingNumber());
    }

    /** DELETE /commands/orders/{id}?reason=... — cancel an order */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> cancelOrder(@PathVariable String id,
                                            @RequestParam(defaultValue = "Customer request") String reason) {
        commandBus.dispatch(new CancelOrderCommand(id, reason));
        return Map.of("orderId", id, "status", "CANCELLED");
    }

    /** Handle domain rule violations (e.g. wrong state transition) */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleBadState(IllegalStateException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }
}
