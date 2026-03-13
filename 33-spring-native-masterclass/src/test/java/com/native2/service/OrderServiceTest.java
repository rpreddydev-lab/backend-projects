package com.native2.service;

import com.native2.api.dto.OrderItemRequest;
import com.native2.api.dto.OrderRequest;
import com.native2.api.dto.OrderResponse;
import com.native2.api.dto.ProductRequest;
import com.native2.api.dto.ProductResponse;
import com.native2.domain.OrderStatus;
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

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductService productService;

    private Long productId;

    @BeforeEach
    void setUp() {
        ProductRequest pr = new ProductRequest();
        pr.setName("Widget");
        pr.setDescription("A fine widget");
        pr.setPrice(new BigDecimal("25.00"));
        pr.setStockQuantity(100);
        pr.setCategory("Gadgets");
        ProductResponse saved = productService.create(pr);
        productId = saved.getId();
    }

    private OrderRequest buildOrderRequest() {
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(productId);
        item.setQuantity(2);

        OrderRequest req = new OrderRequest();
        req.setCustomerName("Alice Smith");
        req.setCustomerEmail("alice@example.com");
        req.setItems(List.of(item));
        return req;
    }

    @Test
    @DisplayName("create order stores order with correct total")
    void createOrder() {
        OrderResponse resp = orderService.create(buildOrderRequest());
        assertThat(resp.getId()).isNotNull();
        assertThat(resp.getCustomerName()).isEqualTo("Alice Smith");
        assertThat(resp.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(resp.getTotalAmount()).isEqualByComparingTo("50.00");
    }

    @Test
    @DisplayName("findAll includes newly created orders")
    void findAll() {
        orderService.create(buildOrderRequest());
        List<OrderResponse> all = orderService.findAll();
        assertThat(all).isNotEmpty();
    }

    @Test
    @DisplayName("findById returns correct order")
    void findById() {
        OrderResponse created = orderService.create(buildOrderRequest());
        OrderResponse found   = orderService.findById(created.getId());
        assertThat(found.getCustomerEmail()).isEqualTo("alice@example.com");
    }

    @Test
    @DisplayName("findById throws for unknown id")
    void findById_notFound() {
        assertThatThrownBy(() -> orderService.findById(999_999L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("updateStatus transitions order to CONFIRMED")
    void updateStatus() {
        OrderResponse created = orderService.create(buildOrderRequest());
        OrderResponse updated = orderService.updateStatus(created.getId(), OrderStatus.CONFIRMED);
        assertThat(updated.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    @DisplayName("cancel sets status to CANCELLED")
    void cancelOrder() {
        OrderResponse created = orderService.create(buildOrderRequest());
        orderService.cancel(created.getId());
        OrderResponse fetched = orderService.findById(created.getId());
        assertThat(fetched.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    @DisplayName("cancel throws IllegalStateException for SHIPPED order")
    void cancelShipped_throws() {
        OrderResponse created = orderService.create(buildOrderRequest());
        orderService.updateStatus(created.getId(), OrderStatus.CONFIRMED);
        orderService.updateStatus(created.getId(), OrderStatus.SHIPPED);

        assertThatThrownBy(() -> orderService.cancel(created.getId()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("create order with unknown product throws EntityNotFoundException")
    void createOrder_unknownProduct() {
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(999_999L);
        item.setQuantity(1);

        OrderRequest req = new OrderRequest();
        req.setCustomerName("Bob");
        req.setCustomerEmail("bob@example.com");
        req.setItems(List.of(item));

        assertThatThrownBy(() -> orderService.create(req))
                .isInstanceOf(EntityNotFoundException.class);
    }
}
