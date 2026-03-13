package com.cloud.masterclass.controller;

import com.cloud.masterclass.dto.OrderDto;
import com.cloud.masterclass.model.OrderStatus;
import com.cloud.masterclass.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.List;

/**
 * Order REST Controller — CRUD endpoints for the Order resource.
 *
 * <p>Demonstrates:
 * <ul>
 *   <li>RESTful resource design ({@code /api/v1/orders})</li>
 *   <li>Request validation with {@code @Valid}</li>
 *   <li>Pagination with {@code @RequestParam}</li>
 *   <li>File upload for invoice PDF (multipart)</li>
 *   <li>Proper HTTP status codes (201 Created with Location header, 204 No Content)</li>
 *   <li>HATEOAS-ready response structure</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // ---------------------------------------------------------------
    // Create
    // ---------------------------------------------------------------

    /**
     * POST /api/v1/orders
     * Create a new order. Returns 201 Created with Location header.
     */
    @PostMapping
    public ResponseEntity<OrderDto.Response> createOrder(
            @Valid @RequestBody OrderDto.CreateRequest request) {

        OrderDto.Response response = orderService.createOrder(request);

        // Return 201 Created with Location: /api/v1/orders/{orderReference}
        URI location = URI.create("/api/v1/orders/" + response.getOrderReference());
        return ResponseEntity.created(location).body(response);
    }

    // ---------------------------------------------------------------
    // Read
    // ---------------------------------------------------------------

    /**
     * GET /api/v1/orders?page=0&size=20&sort=createdAt,desc
     * Paginated list of all orders.
     */
    @GetMapping
    public ResponseEntity<Page<OrderDto.Response>> getOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        Sort sort = sortDir.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        return ResponseEntity.ok(
                orderService.getOrders(PageRequest.of(page, size, sort)));
    }

    /**
     * GET /api/v1/orders/{orderReference}
     * Get a single order by its unique reference. Response is cached in Redis.
     */
    @GetMapping("/{orderReference}")
    public ResponseEntity<OrderDto.Response> getOrder(
            @PathVariable String orderReference) {
        return ResponseEntity.ok(orderService.getOrderByReference(orderReference));
    }

    /**
     * GET /api/v1/orders/customer/{customerId}
     * All orders for a specific customer. Result cached in Redis per customer.
     */
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<OrderDto.Response>> getOrdersByCustomer(
            @PathVariable String customerId) {
        return ResponseEntity.ok(orderService.getOrdersByCustomer(customerId));
    }

    // ---------------------------------------------------------------
    // Update
    // ---------------------------------------------------------------

    /**
     * PATCH /api/v1/orders/{orderReference}/status
     * Update the lifecycle status of an order.
     * Triggers Kafka + SQS + SNS events.
     */
    @PatchMapping("/{orderReference}/status")
    public ResponseEntity<OrderDto.Response> updateStatus(
            @PathVariable String orderReference,
            @Valid @RequestBody OrderDto.UpdateStatusRequest request) {

        return ResponseEntity.ok(
                orderService.updateOrderStatus(orderReference, request.getStatus()));
    }

    // ---------------------------------------------------------------
    // Invoice upload (S3)
    // ---------------------------------------------------------------

    /**
     * POST /api/v1/orders/{orderReference}/invoice
     * Upload an invoice PDF to S3.
     * Returns 201 with the presigned download URL in the Location header.
     */
    @PostMapping("/{orderReference}/invoice")
    public ResponseEntity<Void> uploadInvoice(
            @PathVariable String orderReference,
            @RequestParam("file") MultipartFile file) throws IOException {

        String presignedUrl = orderService.uploadInvoice(orderReference, file.getBytes());
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("X-Invoice-Url", presignedUrl)
                .build();
    }
}
