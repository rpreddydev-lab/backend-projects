package com.testing.service;

import com.testing.dto.OrderItemRequest;
import com.testing.dto.OrderRequest;
import com.testing.entity.*;
import com.testing.repository.OrderRepository;
import com.testing.repository.ProductRepository;
import com.testing.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.*;

/**
 * Pure unit tests for OrderService — demonstrates:
 * - Multi-dependency mocking
 * - Business rule validation (insufficient stock)
 * - Verifying side effects (notificationService called)
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService")
class OrderServiceTest {

    @Mock OrderRepository orderRepository;
    @Mock UserRepository userRepository;
    @Mock ProductRepository productRepository;
    @Mock NotificationService notificationService;

    @InjectMocks
    OrderService orderService;

    private User alice;
    private Product laptop;

    @BeforeEach
    void setUp() {
        alice = new User("Alice", "alice@example.com");
        setId(alice, 1L);

        laptop = new Product("Laptop", new BigDecimal("999.99"), 5);
        setId(laptop, 10L);
    }

    @Nested
    @DisplayName("create")
    class Create {

        @Test
        @DisplayName("creates order and notifies user on success")
        void create_withValidRequest_savesOrderAndSendsNotification() {
            var request = new OrderRequest(1L, List.of(new OrderItemRequest(10L, 2)));

            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(productRepository.findById(10L)).willReturn(Optional.of(laptop));
            given(orderRepository.save(any(Order.class))).willAnswer(inv -> {
                Order o = inv.getArgument(0);
                setId(o, 100L);
                return o;
            });

            var result = orderService.create(request);

            assertThat(result.userId()).isEqualTo(1L);
            assertThat(result.status()).isEqualTo(Order.Status.PENDING);
            assertThat(result.totalAmount()).isEqualByComparingTo("1999.98"); // 999.99 * 2
            then(notificationService).should().notifyOrderCreated(100L, "alice@example.com");
            // Stock should be decremented
            assertThat(laptop.getStockQuantity()).isEqualTo(3); // 5 - 2
        }

        @Test
        @DisplayName("throws NoSuchElementException when user does not exist")
        void create_whenUserNotFound_throws() {
            given(userRepository.findById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() ->
                    orderService.create(new OrderRequest(99L, List.of(new OrderItemRequest(10L, 1)))))
                    .isInstanceOf(NoSuchElementException.class)
                    .hasMessageContaining("99");

            then(orderRepository).should(never()).save(any());
            then(notificationService).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("throws NoSuchElementException when product does not exist")
        void create_whenProductNotFound_throws() {
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(productRepository.findById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() ->
                    orderService.create(new OrderRequest(1L, List.of(new OrderItemRequest(99L, 1)))))
                    .isInstanceOf(NoSuchElementException.class)
                    .hasMessageContaining("99");

            then(notificationService).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("throws IllegalStateException when stock is insufficient")
        void create_whenInsufficientStock_throwsIllegalStateException() {
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(productRepository.findById(10L)).willReturn(Optional.of(laptop));
            // Request 10 units but only 5 in stock
            var request = new OrderRequest(1L, List.of(new OrderItemRequest(10L, 10)));

            assertThatThrownBy(() -> orderService.create(request))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Insufficient stock");

            then(orderRepository).should(never()).save(any());
            then(notificationService).shouldHaveNoInteractions();
            // Stock must NOT have been decremented
            assertThat(laptop.getStockQuantity()).isEqualTo(5);
        }
    }

    @Nested
    @DisplayName("updateStatus")
    class UpdateStatus {

        @Test
        @DisplayName("updates order status")
        void updateStatus_whenOrderExists_updatesAndReturns() {
            var order = new Order(alice);
            setId(order, 1L);
            given(orderRepository.findById(1L)).willReturn(Optional.of(order));
            given(orderRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

            var result = orderService.updateStatus(1L, Order.Status.CONFIRMED);

            assertThat(result.status()).isEqualTo(Order.Status.CONFIRMED);
        }

        @Test
        @DisplayName("throws when order not found")
        void updateStatus_whenOrderNotFound_throws() {
            given(orderRepository.findById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> orderService.updateStatus(99L, Order.Status.CANCELLED))
                    .isInstanceOf(NoSuchElementException.class);
        }
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    private static void setId(Object entity, Long id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
