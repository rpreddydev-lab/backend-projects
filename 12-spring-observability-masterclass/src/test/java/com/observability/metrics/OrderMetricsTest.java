package com.observability.metrics;

import com.observability.entity.Order;
import com.observability.repository.OrderRepository;
import com.observability.service.OrderService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for custom Micrometer metrics.
 *
 * Uses SimpleMeterRegistry (in-memory, no external systems needed)
 * to assert counters, timers, and gauges are recorded correctly.
 */
@ExtendWith(MockitoExtension.class)
class OrderMetricsTest {

    @Mock
    private OrderRepository orderRepository;

    private MeterRegistry meterRegistry;
    private OrderMetrics orderMetrics;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        orderMetrics = new OrderMetrics(meterRegistry, orderRepository);
        orderService = new OrderService(orderRepository, orderMetrics);
    }

    @Test
    void ordersCreatedCounter_incrementsOnCreate() {
        Order saved = new Order("Widget", 2, 49.99, "cust-1");
        when(orderRepository.save(any(Order.class))).thenReturn(saved);

        orderService.create("Widget", 2, 49.99, "cust-1");
        orderService.create("Gadget", 1, 29.99, "cust-2");

        Counter counter = meterRegistry.find("orders.created.total").counter();
        assertThat(counter).isNotNull();
        assertThat(counter.count()).isEqualTo(2.0);
    }

    @Test
    void ordersCancelledCounter_incrementsOnCancel() {
        Order pending = new Order("Widget", 1, 10.0, "cust-1");
        pending.setStatus(Order.Status.PENDING);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(pending));
        when(orderRepository.save(any())).thenReturn(pending);

        orderService.cancel(1L);
        orderService.cancel(1L);

        Counter counter = meterRegistry.find("orders.cancelled.total").counter();
        assertThat(counter).isNotNull();
        assertThat(counter.count()).isEqualTo(2.0);
    }

    @Test
    void orderAmountSummary_recordsEachAmount() {
        Order saved = new Order("Widget", 1, 100.0, "cust-1");
        when(orderRepository.save(any())).thenReturn(saved);

        orderService.create("Widget", 1, 100.0, "cust-1");
        orderService.create("Thing", 1, 200.0, "cust-2");

        io.micrometer.core.instrument.DistributionSummary summary =
                meterRegistry.find("orders.amount").summary();
        assertThat(summary).isNotNull();
        assertThat(summary.count()).isEqualTo(2);
        assertThat(summary.totalAmount()).isEqualTo(300.0);
    }

    @Test
    void orderProcessingTimer_recordsDuration() {
        Order processing = new Order("Widget", 1, 10.0, "cust-1");
        processing.setStatus(Order.Status.PENDING);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(processing));
        when(orderRepository.save(any())).thenReturn(processing);

        orderService.process(1L);

        Timer timer = meterRegistry.find("orders.processing.duration").timer();
        assertThat(timer).isNotNull();
        assertThat(timer.count()).isEqualTo(1);
    }

    @Test
    void pendingGauge_reflectsRepositoryCount() {
        when(orderRepository.countByStatus(Order.Status.PENDING)).thenReturn(42L);

        double gaugeValue = meterRegistry.find("orders.pending.count").gauge().value();
        assertThat(gaugeValue).isEqualTo(42.0);
    }

    @Test
    void revenueGauge_reflectsCompletedRevenue() {
        when(orderRepository.sumCompletedAmount()).thenReturn(1500.75);

        double gaugeValue = meterRegistry.find("orders.completed.revenue").gauge().value();
        assertThat(gaugeValue).isEqualTo(1500.75);
    }
}
