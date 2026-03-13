package com.microservices.orderservice.service;

import com.microservices.orderservice.client.InventoryClient;
import com.microservices.orderservice.dto.InventoryResponse;
import com.microservices.orderservice.dto.OrderDto;
import com.microservices.orderservice.exception.InsufficientStockException;
import com.microservices.orderservice.exception.OrderNotFoundException;
import com.microservices.orderservice.model.Order;
import com.microservices.orderservice.model.OrderStatus;
import com.microservices.orderservice.repository.OrderRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.messaging.Message;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link OrderService}.
 *
 * Spring Cloud concepts exercised:
 * - OpenFeign client mocked (InventoryClient)
 * - StreamBridge (Spring Cloud Stream) mocked — verifies OrderEvent is published
 * - Resilience4j annotations on InventoryClient are not active here (unit scope)
 * - MeterRegistry uses SimpleMeterRegistry (no Prometheus exporter)
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private InventoryClient inventoryClient;
    @Mock
    private StreamBridge streamBridge;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(
                orderRepository, inventoryClient, streamBridge,
                new SimpleMeterRegistry());
    }

    // ── Helper factories ──────────────────────────────────────────────────────

    private OrderDto.CreateRequest createRequest() {
        OrderDto.CreateRequest req = new OrderDto.CreateRequest();
        req.setCustomerId("CUST-001");
        req.setProductCode("SKU-A");
        req.setProductName("Widget Pro");
        req.setQuantity(3);
        req.setUnitPrice(new BigDecimal("10.00"));
        return req;
    }

    private InventoryResponse inStockResponse() {
        InventoryResponse r = new InventoryResponse();
        r.setProductCode("SKU-A");
        r.setAvailableQuantity(50);
        r.setInStock(true);
        r.setMessage("In stock");
        return r;
    }

    private Order savedOrder(OrderDto.CreateRequest req) {
        Order o = new Order();
        o.setCustomerId(req.getCustomerId());
        o.setProductCode(req.getProductCode());
        o.setProductName(req.getProductName());
        o.setQuantity(req.getQuantity());
        o.setUnitPrice(req.getUnitPrice());
        o.setTotalAmount(req.getUnitPrice().multiply(BigDecimal.valueOf(req.getQuantity())));
        o.setStatus(OrderStatus.PENDING);
        o.setOrderReference("ORD-TESTABCD");
        return o;
    }

    // ── createOrder ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("createOrder — in stock → saves order, reserves stock, publishes event")
    void createOrder_inStock_savesAndPublishes() {
        OrderDto.CreateRequest req = createRequest();
        Order saved = savedOrder(req);

        given(inventoryClient.checkAvailability("SKU-A", 3)).willReturn(inStockResponse());
        given(inventoryClient.reserveStock("SKU-A", 3)).willReturn(inStockResponse());
        given(orderRepository.save(any(Order.class))).willReturn(saved);

        OrderDto.Response response = orderService.createOrder(req);

        // Verify order returned with correct data
        assertThat(response).isNotNull();
        assertThat(response.getCustomerId()).isEqualTo("CUST-001");
        assertThat(response.getProductCode()).isEqualTo("SKU-A");
        assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.getTotalAmount()).isEqualByComparingTo("30.00");

        // Verify Spring Cloud Stream published the event
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Message<Object>> msgCaptor =
                ArgumentCaptor.forClass((Class<Message<Object>>) (Class<?>) Message.class);
        verify(streamBridge).send(eq("orderEvents-out-0"), msgCaptor.capture());
        assertThat(msgCaptor.getValue().getHeaders().get("eventType")).isEqualTo("ORDER_PLACED");
    }

    @Test
    @DisplayName("createOrder — out of stock → throws InsufficientStockException, no order saved")
    void createOrder_outOfStock_throws() {
        OrderDto.CreateRequest req = createRequest();

        InventoryResponse outOfStock = new InventoryResponse();
        outOfStock.setProductCode("SKU-A");
        outOfStock.setAvailableQuantity(0);
        outOfStock.setInStock(false);
        outOfStock.setMessage("Insufficient stock");

        given(inventoryClient.checkAvailability("SKU-A", 3)).willReturn(outOfStock);

        assertThatThrownBy(() -> orderService.createOrder(req))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("SKU-A");

        // No order persisted and no event published
        verify(orderRepository, never()).save(any());
        verify(streamBridge, never()).send(anyString(), any());
    }

    // ── getOrder ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getOrder — existing reference → returns response DTO")
    void getOrder_found() {
        Order order = new Order();
        order.setOrderReference("ORD-FOUND01");
        order.setCustomerId("CUST-002");
        order.setProductCode("SKU-B");
        order.setProductName("Gadget");
        order.setQuantity(1);
        order.setUnitPrice(new BigDecimal("99.99"));
        order.setTotalAmount(new BigDecimal("99.99"));
        order.setStatus(OrderStatus.PENDING);

        given(orderRepository.findByOrderReference("ORD-FOUND01"))
                .willReturn(Optional.of(order));

        OrderDto.Response response = orderService.getOrder("ORD-FOUND01");

        assertThat(response.getOrderReference()).isEqualTo("ORD-FOUND01");
        assertThat(response.getCustomerId()).isEqualTo("CUST-002");
        assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    @DisplayName("getOrder — unknown reference → throws OrderNotFoundException")
    void getOrder_notFound() {
        given(orderRepository.findByOrderReference("ORD-NOTEXIST"))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrder("ORD-NOTEXIST"))
                .isInstanceOf(OrderNotFoundException.class);
    }

    // ── cancelOrder ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("cancelOrder — PENDING order → status CANCELLED, event published")
    void cancelOrder_pending_succeeds() {
        Order pending = new Order();
        pending.setOrderReference("ORD-CANCEL1");
        pending.setCustomerId("CUST-003");
        pending.setProductCode("SKU-C");
        pending.setProductName("Doohickey");
        pending.setQuantity(2);
        pending.setUnitPrice(new BigDecimal("5.00"));
        pending.setTotalAmount(new BigDecimal("10.00"));
        pending.setStatus(OrderStatus.PENDING);

        Order cancelled = new Order();
        cancelled.setOrderReference("ORD-CANCEL1");
        cancelled.setCustomerId("CUST-003");
        cancelled.setProductCode("SKU-C");
        cancelled.setProductName("Doohickey");
        cancelled.setQuantity(2);
        cancelled.setUnitPrice(new BigDecimal("5.00"));
        cancelled.setTotalAmount(new BigDecimal("10.00"));
        cancelled.setStatus(OrderStatus.CANCELLED);

        given(orderRepository.findByOrderReference("ORD-CANCEL1"))
                .willReturn(Optional.of(pending));
        given(orderRepository.save(any(Order.class))).willReturn(cancelled);

        OrderDto.Response response = orderService.cancelOrder("ORD-CANCEL1");

        assertThat(response.getStatus()).isEqualTo(OrderStatus.CANCELLED);

        // ORDER_CANCELLED event must be published
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Message<Object>> msgCaptor =
                ArgumentCaptor.forClass((Class<Message<Object>>) (Class<?>) Message.class);
        verify(streamBridge).send(eq("orderEvents-out-0"), msgCaptor.capture());
        assertThat(msgCaptor.getValue().getHeaders().get("eventType")).isEqualTo("ORDER_CANCELLED");
    }

    @Test
    @DisplayName("cancelOrder — SHIPPED order → throws IllegalStateException")
    void cancelOrder_shipped_throws() {
        Order shipped = new Order();
        shipped.setOrderReference("ORD-SHIPPED");
        shipped.setStatus(OrderStatus.SHIPPED);
        shipped.setCustomerId("CUST-004");
        shipped.setProductCode("SKU-D");
        shipped.setProductName("Item");
        shipped.setQuantity(1);
        shipped.setUnitPrice(new BigDecimal("1.00"));
        shipped.setTotalAmount(new BigDecimal("1.00"));

        given(orderRepository.findByOrderReference("ORD-SHIPPED"))
                .willReturn(Optional.of(shipped));

        assertThatThrownBy(() -> orderService.cancelOrder("ORD-SHIPPED"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SHIPPED");
    }

    // ── getOrdersByCustomer ───────────────────────────────────────────────────

    @Test
    @DisplayName("getOrdersByCustomer — returns all matching orders as DTOs")
    void getOrdersByCustomer_returnsList() {
        Order o1 = new Order();
        o1.setOrderReference("ORD-C001-1");
        o1.setCustomerId("CUST-005");
        o1.setProductCode("SKU-E");
        o1.setProductName("Thing");
        o1.setQuantity(1);
        o1.setUnitPrice(new BigDecimal("20.00"));
        o1.setTotalAmount(new BigDecimal("20.00"));
        o1.setStatus(OrderStatus.CONFIRMED);

        given(orderRepository.findByCustomerId("CUST-005")).willReturn(List.of(o1));

        List<OrderDto.Response> results = orderService.getOrdersByCustomer("CUST-005");

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getCustomerId()).isEqualTo("CUST-005");
    }
}
