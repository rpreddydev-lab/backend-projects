package com.kafka.masterclass.controller;

import com.kafka.masterclass.dlq.DeadLetterRecord;
import com.kafka.masterclass.dto.ApiResponse;
import com.kafka.masterclass.dto.CreateOrderRequest;
import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import com.kafka.masterclass.producer.CompactedTopicProducer;
import com.kafka.masterclass.producer.OrderProducer;
import com.kafka.masterclass.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST Controller for Kafka Masterclass demonstrations.
 *
 * Endpoints:
 *  POST /api/orders              — async produce (fire-and-forget)
 *  POST /api/orders/transactional — exactly-once transactional produce
 *  POST /api/orders/fanout       — fan-out to 5 topics in one transaction
 *  POST /api/orders/sync         — sync produce (blocking, returns offset)
 *  POST /api/orders/{id}/status  — publish status update
 *  POST /api/orders/partition    — send to a specific partition
 *  GET  /api/orders/dlq          — list DLQ records
 *  POST /api/orders/dlq/{id}/replay — replay a DLQ record
 *  POST /api/users/{id}/compact  — upsert on compacted topic
 *  DELETE /api/users/{id}/compact — tombstone on compacted topic
 */
@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderService             orderService;
    private final OrderProducer            orderProducer;
    private final CompactedTopicProducer   compactedTopicProducer;

    public OrderController(OrderService orderService,
                           OrderProducer orderProducer,
                           CompactedTopicProducer compactedTopicProducer) {
        this.orderService           = orderService;
        this.orderProducer          = orderProducer;
        this.compactedTopicProducer = compactedTopicProducer;
    }

    // ── Produce ──────────────────────────────────────────────────────────────

    @PostMapping("/orders")
    public ResponseEntity<ApiResponse<String>> createOrder(
            @Valid @RequestBody CreateOrderRequest req) {
        String orderId = orderService.createOrder(req);
        return ResponseEntity.accepted()
                .body(ApiResponse.ok("Order queued for async publish", orderId));
    }

    @PostMapping("/orders/transactional")
    public ResponseEntity<ApiResponse<String>> createOrderTransactional(
            @Valid @RequestBody CreateOrderRequest req) {
        String orderId = orderService.createOrderTransactional(req);
        return ResponseEntity.ok(ApiResponse.ok("Order published transactionally", orderId));
    }

    @PostMapping("/orders/fanout")
    public ResponseEntity<ApiResponse<String>> createOrderFanOut(
            @Valid @RequestBody CreateOrderRequest req) {
        String orderId = orderService.createOrderWithFanOut(req);
        return ResponseEntity.ok(ApiResponse.ok("Order fanned out to 5 topics", orderId));
    }

    @PostMapping("/orders/sync")
    public ResponseEntity<ApiResponse<String>> createOrderSync(
            @Valid @RequestBody CreateOrderRequest req) {
        OrderEvent order = OrderEvent.builder()
                .orderId(UUID.randomUUID().toString())
                .customerId(req.getCustomerId())
                .productId(req.getProductId())
                .quantity(req.getQuantity())
                .price(req.getPrice())
                .status(OrderStatus.CREATED)
                .correlationId(UUID.randomUUID().toString())
                .build();
        var result = orderProducer.sendOrderSync(order);
        return ResponseEntity.ok(ApiResponse.ok(
                "Order published sync at offset " + result.getRecordMetadata().offset(),
                order.getOrderId()));
    }

    @PostMapping("/orders/{orderId}/status")
    public ResponseEntity<ApiResponse<Void>> updateStatus(
            @PathVariable String orderId,
            @RequestParam OrderStatus status) {
        orderProducer.sendStatusUpdate(orderId, status, UUID.randomUUID().toString());
        return ResponseEntity.accepted().body(ApiResponse.ok("Status update queued", null));
    }

    @PostMapping("/orders/partition")
    public ResponseEntity<ApiResponse<String>> sendToPartition(
            @Valid @RequestBody CreateOrderRequest req,
            @RequestParam(defaultValue = "0") int partition) {
        OrderEvent order = OrderEvent.builder()
                .orderId(UUID.randomUUID().toString())
                .customerId(req.getCustomerId())
                .productId(req.getProductId())
                .quantity(req.getQuantity())
                .price(req.getPrice())
                .status(OrderStatus.CREATED)
                .build();
        orderProducer.sendToPartition(order, partition);
        return ResponseEntity.accepted()
                .body(ApiResponse.ok("Order sent to partition " + partition, order.getOrderId()));
    }

    // ── DLQ management ───────────────────────────────────────────────────────

    @GetMapping("/orders/dlq")
    public ResponseEntity<ApiResponse<List<DeadLetterRecord>>> getDlqRecords() {
        return ResponseEntity.ok(ApiResponse.ok("DLQ records", orderService.getDlqRecords()));
    }

    @PostMapping("/orders/dlq/{id}/replay")
    public ResponseEntity<ApiResponse<Void>> replayDlq(@PathVariable Long id) {
        orderService.replayDlqRecord(id);
        return ResponseEntity.ok(ApiResponse.ok("DLQ record replayed", null));
    }

    // ── Compacted topic ───────────────────────────────────────────────────────

    @PostMapping("/users/{userId}/compact")
    public ResponseEntity<ApiResponse<Void>> upsertUser(
            @PathVariable String userId,
            @RequestBody Object userState) {
        compactedTopicProducer.upsertUser(userId, userState);
        return ResponseEntity.accepted()
                .body(ApiResponse.ok("User state upserted on compacted topic", null));
    }

    @DeleteMapping("/users/{userId}/compact")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable String userId) {
        compactedTopicProducer.deleteUser(userId);
        return ResponseEntity.accepted()
                .body(ApiResponse.ok("Tombstone published — user will be deleted from compacted topic", null));
    }
}
