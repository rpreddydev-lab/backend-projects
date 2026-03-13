package com.openapi.api;

import com.openapi.domain.OrderStatus;
import com.openapi.dto.ApiError;
import com.openapi.dto.OrderRequest;
import com.openapi.dto.OrderResponse;
import com.openapi.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Order management — v1 public API.
 */
@Tag(name = "Orders", description = "Order placement, tracking and status management")
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @Operation(summary = "List all orders",
               security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Order list",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = OrderResponse.class))))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public List<OrderResponse> findAll() {
        return orderService.findAll();
    }

    @Operation(summary = "Get order by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order found",
                    content = @Content(schema = @Schema(implementation = OrderResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public OrderResponse findById(
            @Parameter(description = "Order ID", example = "42", required = true)
            @PathVariable Long id) {
        return orderService.findById(id);
    }

    @Operation(summary = "Get order by order number",
               description = "Retrieve a specific order using its human-readable order reference (e.g. `ORD-A1B2C3D4`).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order found",
                    content = @Content(schema = @Schema(implementation = OrderResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping(value = "/number/{orderNumber}", produces = MediaType.APPLICATION_JSON_VALUE)
    public OrderResponse findByOrderNumber(
            @Parameter(description = "Order reference number", example = "ORD-A1B2C3D4", required = true)
            @PathVariable String orderNumber) {
        return orderService.findByOrderNumber(orderNumber);
    }

    @Operation(summary = "List orders by customer email")
    @ApiResponse(responseCode = "200", description = "Orders for customer",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = OrderResponse.class))))
    @GetMapping(value = "/customer/{email}", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<OrderResponse> findByCustomer(
            @Parameter(description = "Customer email address", example = "alice@example.com", required = true)
            @PathVariable String email) {
        return orderService.findByCustomerEmail(email);
    }

    @Operation(summary = "List orders by status")
    @ApiResponse(responseCode = "200", description = "Orders with the specified status",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = OrderResponse.class))))
    @GetMapping(value = "/status/{status}", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<OrderResponse> findByStatus(
            @Parameter(description = "Order status filter",
                       schema = @Schema(implementation = OrderStatus.class), required = true)
            @PathVariable OrderStatus status) {
        return orderService.findByStatus(status);
    }

    @Operation(summary = "Place a new order",
               description = "Creates a new order. Products must exist; quantities must be positive.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order placed successfully",
                    content = @Content(schema = @Schema(implementation = OrderResponse.class))),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.create(request));
    }

    @Operation(summary = "Update order status",
               description = "Transitions an order to a new status. Terminal states (CANCELLED, DELIVERED) cannot be changed.",
               security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated",
                    content = @Content(schema = @Schema(implementation = OrderResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Order is in a terminal state",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping(value = "/{id}/status", produces = MediaType.APPLICATION_JSON_VALUE)
    public OrderResponse updateStatus(
            @Parameter(description = "Order ID", example = "42", required = true)
            @PathVariable Long id,
            @Parameter(description = "New status value", required = true,
                       schema = @Schema(implementation = OrderStatus.class))
            @RequestParam OrderStatus status) {
        return orderService.updateStatus(id, status);
    }

    @Operation(summary = "Cancel an order",
               description = "Cancels a PENDING or CONFIRMED order. SHIPPED and DELIVERED orders cannot be cancelled.",
               security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Order cancelled"),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Order cannot be cancelled in current state",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancel(
            @Parameter(description = "Order ID", example = "42", required = true)
            @PathVariable Long id) {
        orderService.cancel(id);
        return ResponseEntity.noContent().build();
    }
}
