package com.observability.health;

import com.observability.entity.Order;
import com.observability.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderQueueHealthIndicatorTest {

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderQueueHealthIndicator healthIndicator;

    @Test
    void health_normalLoad_returnsUp() {
        when(orderRepository.countByStatus(Order.Status.PENDING)).thenReturn(10L);
        when(orderRepository.countByStatus(Order.Status.PROCESSING)).thenReturn(5L);
        when(orderRepository.countByStatus(Order.Status.COMPLETED)).thenReturn(100L);

        Health health = healthIndicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsKey("pending");
        assertThat(health.getDetails().get("pending")).isEqualTo(10L);
    }

    @Test
    void health_tooManyStuckProcessing_returnsDown() {
        when(orderRepository.countByStatus(Order.Status.PENDING)).thenReturn(5L);
        when(orderRepository.countByStatus(Order.Status.PROCESSING)).thenReturn(101L);
        when(orderRepository.countByStatus(Order.Status.COMPLETED)).thenReturn(50L);

        Health health = healthIndicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails().get("reason")).isEqualTo("Too many stuck PROCESSING orders");
    }

    @Test
    void health_hugePendingQueue_returnsOutOfService() {
        when(orderRepository.countByStatus(Order.Status.PENDING)).thenReturn(501L);
        when(orderRepository.countByStatus(Order.Status.PROCESSING)).thenReturn(10L);
        when(orderRepository.countByStatus(Order.Status.COMPLETED)).thenReturn(200L);

        Health health = healthIndicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.OUT_OF_SERVICE);
        assertThat(health.getDetails().get("reason")).isEqualTo("PENDING queue is very large");
    }
}
