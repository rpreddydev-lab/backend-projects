package com.cqrs.api;

import com.cqrs.application.query.*;
import com.cqrs.cqrs.QueryBus;
import com.cqrs.domain.model.OrderStatus;
import com.cqrs.infrastructure.eventstore.StoredEvent;
import com.cqrs.readmodel.OrderView;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OrderQueryController — the READ side of the CQRS API.
 *
 * All endpoints here are read-only. They:
 *   1. Construct a typed Query object
 *   2. Dispatch through the QueryBus
 *   3. Return the result from the read model (OrderView projection)
 *
 * Separation principle: this controller never writes to the write model.
 * It only reads from denormalized projections — fast, no joins.
 */
@RestController
@RequestMapping("/queries/orders")
public class OrderQueryController {

    private final QueryBus queryBus;

    public OrderQueryController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    /** GET /queries/orders/{id} — get order details by ID */
    @GetMapping("/{id}")
    public ResponseEntity<OrderView> getOrderById(@PathVariable String id) {
        OrderView view = queryBus.dispatch(new GetOrderByIdQuery(id));
        if (view == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(view);
    }

    /** GET /queries/orders?customerId=... — get all orders for a customer */
    @GetMapping
    public List<OrderView> getOrdersByCustomer(@RequestParam String customerId) {
        return queryBus.dispatch(new GetOrdersByCustomerQuery(customerId));
    }

    /** GET /queries/orders/status/{status} — get all orders by status */
    @GetMapping("/status/{status}")
    public List<OrderView> getOrdersByStatus(@PathVariable OrderStatus status) {
        return queryBus.dispatch(new GetOrdersByStatusQuery(status));
    }

    /** GET /queries/orders/{id}/history — event history (audit trail) */
    @GetMapping("/{id}/history")
    public List<StoredEvent> getOrderHistory(@PathVariable String id) {
        return queryBus.dispatch(new GetOrderEventHistoryQuery(id));
    }
}
