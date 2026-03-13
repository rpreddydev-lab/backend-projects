package com.saga.api;

import com.saga.dto.CreateOrderRequest;
import com.saga.dto.OrderResponse;
import com.saga.model.Order;
import com.saga.model.SagaLog;
import com.saga.repository.OrderRepository;
import com.saga.repository.SagaLogRepository;
import com.saga.service.OrderSagaOrchestrator;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderSagaOrchestrator orchestrator;
    private final OrderRepository       orderRepository;
    private final SagaLogRepository     sagaLogRepository;

    public OrderController(OrderSagaOrchestrator orchestrator,
                            OrderRepository orderRepository,
                            SagaLogRepository sagaLogRepository) {
        this.orchestrator      = orchestrator;
        this.orderRepository   = orderRepository;
        this.sagaLogRepository = sagaLogRepository;
    }

    /** Place a new order and kick off the saga. */
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest req) {
        Order order = orchestrator.startSaga(
                req.customerId(), req.productId(), req.quantity(), req.amount());
        return ResponseEntity.status(HttpStatus.CREATED).body(OrderResponse.from(order));
    }

    /** Retrieve current order state. */
    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrder(@PathVariable String id) {
        return orderRepository.findById(id)
                .map(OrderResponse::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** Retrieve all saga-log entries for an order. */
    @GetMapping("/{id}/logs")
    public ResponseEntity<List<SagaLog>> getSagaLogs(@PathVariable String id) {
        if (!orderRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(sagaLogRepository.findByOrderIdOrderByOccurredAtAsc(id));
    }
}
