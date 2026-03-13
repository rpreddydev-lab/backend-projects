package com.openapi.service;

import com.openapi.domain.OrderStatus;
import com.openapi.dto.OrderItemRequest;
import com.openapi.dto.OrderRequest;
import com.openapi.dto.OrderResponse;
import com.openapi.dto.ProductRequest;
import com.openapi.dto.ProductResponse;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class OrderServiceTest {

    @Autowired OrderService orderService;
    @Autowired ProductService productService;

    private Long productId;

    @BeforeEach
    void setUp() {
        ProductRequest pr = new ProductRequest();
        pr.setName("Widget");
        pr.setSku("WDG-001");
        pr.setPrice(new BigDecimal("25.00"));
        pr.setStockQuantity(100);
        pr.setCategory("Gadgets");
        productId = productService.create(pr).getId();
    }

    private OrderRequest buildOrderRequest() {
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(productId);
        item.setQuantity(3);

        OrderRequest req = new OrderRequest();
        req.setCustomerName("Bob Jones");
        req.setCustomerEmail("bob@example.com");
        req.setItems(List.of(item));
        return req;
    }

    @Test @DisplayName("create order generates order number and correct total")
    void createOrder() {
        OrderResponse resp = orderService.create(buildOrderRequest());
        assertThat(resp.getId()).isNotNull();
        assertThat(resp.getOrderNumber()).startsWith("ORD-");
        assertThat(resp.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(resp.getTotalAmount()).isEqualByComparingTo("75.00");
    }

    @Test @DisplayName("findByOrderNumber retrieves created order")
    void findByOrderNumber() {
        OrderResponse created = orderService.create(buildOrderRequest());
        OrderResponse found   = orderService.findByOrderNumber(created.getOrderNumber());
        assertThat(found.getId()).isEqualTo(created.getId());
    }

    @Test @DisplayName("findByCustomerEmail returns matching orders")
    void findByCustomerEmail() {
        orderService.create(buildOrderRequest());
        List<OrderResponse> orders = orderService.findByCustomerEmail("bob@example.com");
        assertThat(orders).isNotEmpty();
        assertThat(orders).allMatch(o -> "bob@example.com".equals(o.getCustomerEmail()));
    }

    @Test @DisplayName("updateStatus transitions order correctly")
    void updateStatus() {
        OrderResponse created = orderService.create(buildOrderRequest());
        OrderResponse updated = orderService.updateStatus(created.getId(), OrderStatus.CONFIRMED);
        assertThat(updated.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test @DisplayName("cancel sets status CANCELLED")
    void cancelOrder() {
        OrderResponse created = orderService.create(buildOrderRequest());
        orderService.cancel(created.getId());
        assertThat(orderService.findById(created.getId()).getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test @DisplayName("cancel throws for SHIPPED order")
    void cancelShipped_throws() {
        OrderResponse created = orderService.create(buildOrderRequest());
        orderService.updateStatus(created.getId(), OrderStatus.CONFIRMED);
        orderService.updateStatus(created.getId(), OrderStatus.SHIPPED);
        assertThatThrownBy(() -> orderService.cancel(created.getId()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test @DisplayName("create with unknown product throws EntityNotFoundException")
    void createWithUnknownProduct() {
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(999_999L);
        item.setQuantity(1);
        OrderRequest req = new OrderRequest();
        req.setCustomerName("X");
        req.setCustomerEmail("x@example.com");
        req.setItems(List.of(item));
        assertThatThrownBy(() -> orderService.create(req))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test @DisplayName("findByStatus returns only matching orders")
    void findByStatus() {
        orderService.create(buildOrderRequest());
        List<OrderResponse> pending = orderService.findByStatus(OrderStatus.PENDING);
        assertThat(pending).isNotEmpty();
        assertThat(pending).allMatch(o -> OrderStatus.PENDING == o.getStatus());
    }
}
