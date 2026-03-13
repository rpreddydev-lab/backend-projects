package com.redis.masterclass.controller;

import com.redis.masterclass.dto.ApiResponse;
import com.redis.masterclass.model.Order;
import com.redis.masterclass.stream.OrderStreamConsumer;
import com.redis.masterclass.stream.OrderStreamProducer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * StreamController — Redis Streams via REST
 *
 * Demonstrates XADD / XREADGROUP / XACK / XLEN / consumer group management
 */
@RestController
@RequestMapping("/api/streams")
public class StreamController {

    private final OrderStreamProducer producer;
    private final OrderStreamConsumer consumer;

    public StreamController(OrderStreamProducer producer, OrderStreamConsumer consumer) {
        this.producer = producer;
        this.consumer = consumer;
    }

    @PostMapping("/orders")
    public ResponseEntity<ApiResponse<String>> publishOrder(@RequestBody Order order) {
        if (order.getOrderId() == null) order.setOrderId(UUID.randomUUID().toString());
        if (order.getCreatedAt() == null) order.setCreatedAt(LocalDateTime.now());
        if (order.getStatus() == null) order.setStatus(Order.OrderStatus.PENDING);

        String entryId = producer.publishOrder(order);
        return ResponseEntity.ok(ApiResponse.ok("Order published to stream", entryId));
    }

    @PostMapping("/demo-order")
    public ResponseEntity<ApiResponse<String>> publishDemoOrder() {
        Order order = new Order();
        order.setOrderId(UUID.randomUUID().toString());
        order.setUserId("user-" + (int)(Math.random() * 1000));
        order.setProductId("p00" + (int)(Math.random() * 9 + 1));
        order.setQuantity((int)(Math.random() * 5) + 1);
        order.setTotalAmount(new BigDecimal("99.99"));
        order.setStatus(Order.OrderStatus.PENDING);
        order.setCreatedAt(LocalDateTime.now());

        String entryId = producer.publishOrder(order);
        return ResponseEntity.ok(ApiResponse.ok("Demo order published", entryId));
    }

    @GetMapping("/pending")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getPending() {
        List<MapRecord<String, Object, Object>> pending = consumer.getPendingMessages();
        List<Map<String, Object>> result = pending.stream()
                .map(r -> {
                    java.util.Map<String, Object> entry = new java.util.LinkedHashMap<>();
                    entry.put("id", r.getId().getValue());
                    entry.put("data", r.getValue());
                    return entry;
                })
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/length")
    public ResponseEntity<ApiResponse<Long>> streamLength() {
        return ResponseEntity.ok(ApiResponse.ok(consumer.getStreamLength()));
    }
}
