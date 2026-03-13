package com.saga.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.saga.event.*;
import com.saga.model.*;
import com.saga.repository.OrderRepository;
import com.saga.repository.OutboxEventRepository;
import com.saga.repository.SagaLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrderSagaOrchestratorTest {

    @Mock OrderRepository       orderRepository;
    @Mock SagaLogRepository     sagaLogRepository;
    @Mock OutboxEventRepository outboxEventRepository;

    private OrderSagaOrchestrator orchestrator;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        orchestrator = new OrderSagaOrchestrator(
                orderRepository, sagaLogRepository, outboxEventRepository, mapper);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void startSaga_persistsOrderWithPaymentPendingState() {
        Order order = orchestrator.startSaga("C1", "P1", 2, new BigDecimal("99.99"));
        assertThat(order.getSagaState()).isEqualTo(SagaState.PAYMENT_PENDING);
        assertThat(order.getCorrelationId()).isNotBlank();
        verify(outboxEventRepository).save(argThat(o ->
                o.getTopic().equals("order-created") && !o.isPublished()));
    }

    @Test
    void startSaga_writesOneSagaLogEntry() {
        orchestrator.startSaga("C1", "P1", 2, new BigDecimal("50"));
        verify(sagaLogRepository, times(1)).save(any(SagaLog.class));
    }

    @Test
    void onPaymentResult_success_transitionsToInventoryPending() {
        Order order = buildOrder(SagaState.PAYMENT_PENDING);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        orchestrator.onPaymentResult(successPayment(order));
        assertThat(order.getSagaState()).isEqualTo(SagaState.INVENTORY_PENDING);
    }

    @Test
    void onPaymentResult_failure_transitionsToCompensated() {
        Order order = buildOrder(SagaState.PAYMENT_PENDING);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        PaymentResultEvent failed = new PaymentResultEvent(
                UUID.randomUUID().toString(), order.getId(), order.getCorrelationId(),
                false, null, "Insufficient funds");
        orchestrator.onPaymentResult(failed);
        assertThat(order.getSagaState()).isEqualTo(SagaState.COMPENSATED);
        assertThat(order.getFailureReason()).isEqualTo("Insufficient funds");
        verify(outboxEventRepository).save(argThat(o -> o.getTopic().equals("order-cancelled")));
    }

    @Test
    void onInventoryResult_success_transitionsToShippingPending() {
        Order order = buildOrder(SagaState.INVENTORY_PENDING);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        orchestrator.onInventoryResult(successInventory(order));
        assertThat(order.getSagaState()).isEqualTo(SagaState.SHIPPING_PENDING);
    }

    @Test
    void onInventoryResult_failure_compensates() {
        Order order = buildOrder(SagaState.INVENTORY_PENDING);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        InventoryResultEvent failed = new InventoryResultEvent(
                UUID.randomUUID().toString(), order.getId(), order.getCorrelationId(),
                false, null, "Out of stock");
        orchestrator.onInventoryResult(failed);
        assertThat(order.getSagaState()).isEqualTo(SagaState.COMPENSATED);
    }

    @Test
    void onShippingResult_success_completesOrder() {
        Order order = buildOrder(SagaState.SHIPPING_PENDING);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        ShippingResultEvent result = new ShippingResultEvent(
                UUID.randomUUID().toString(), order.getId(), order.getCorrelationId(),
                true, "TRK-ABC123", null);
        orchestrator.onShippingResult(result);
        assertThat(order.getSagaState()).isEqualTo(SagaState.COMPLETED);
    }

    @Test
    void onShippingResult_failure_compensates() {
        Order order = buildOrder(SagaState.SHIPPING_PENDING);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        ShippingResultEvent failed = new ShippingResultEvent(
                UUID.randomUUID().toString(), order.getId(), order.getCorrelationId(),
                false, null, "Shipping partner unavailable");
        orchestrator.onShippingResult(failed);
        assertThat(order.getSagaState()).isEqualTo(SagaState.COMPENSATED);
        verify(outboxEventRepository).save(argThat(o -> o.getTopic().equals("order-cancelled")));
    }

    @Test
    void onPaymentResult_orderNotFound_throwsIllegalState() {
        when(orderRepository.findById(anyString())).thenReturn(Optional.empty());
        PaymentResultEvent event = successPayment(buildOrder(SagaState.PAYMENT_PENDING));
        assertThatThrownBy(() -> orchestrator.onPaymentResult(event))
                .isInstanceOf(IllegalStateException.class);
    }

    // Helpers

    private Order buildOrder(SagaState state) {
        Order o = new Order("CUST1", "PROD1", 5, new BigDecimal("199.99"), UUID.randomUUID().toString());
        o.setSagaState(state);
        try {
            var field = Order.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(o, UUID.randomUUID().toString());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return o;
    }

    private PaymentResultEvent successPayment(Order order) {
        return new PaymentResultEvent(
                UUID.randomUUID().toString(), order.getId(), order.getCorrelationId(),
                true, "TXN-" + UUID.randomUUID().toString().substring(0, 8), null);
    }

    private InventoryResultEvent successInventory(Order order) {
        return new InventoryResultEvent(
                UUID.randomUUID().toString(), order.getId(), order.getCorrelationId(),
                true, "RES-" + UUID.randomUUID().toString().substring(0, 8), null);
    }
}
