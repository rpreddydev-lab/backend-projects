package com.saga.service;

import com.saga.model.OutboxEvent;
import com.saga.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock OutboxEventRepository          outboxEventRepository;
    @Mock KafkaTemplate<String, String>  kafkaTemplate;

    @InjectMocks OutboxPublisher publisher;

    @Test
    void publishPendingEvents_noEvents_doesNothing() {
        when(outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of());
        publisher.publishPendingEvents();
        verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void publishPendingEvents_oneEvent_sendsAndMarksPublished() {
        OutboxEvent event = new OutboxEvent("order-1", "Order", "OrderCreatedEvent",
                "order-created", "{\"orderId\":\"order-1\"}");

        when(outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(event));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(i -> i.getArgument(0));

        publisher.publishPendingEvents();

        verify(kafkaTemplate).send(eq("order-created"), eq("order-1"), anyString());
        ArgumentCaptor<OutboxEvent> cap = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(cap.capture());
        assertThat(cap.getValue().isPublished()).isTrue();
    }

    @Test
    void publishPendingEvents_kafkaThrows_eventNotMarkedPublished() {
        OutboxEvent event = new OutboxEvent("order-2", "Order", "OrderCreatedEvent",
                "order-created", "{}");

        when(outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(event));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("Kafka unavailable"));

        publisher.publishPendingEvents(); // must not throw

        verify(outboxEventRepository, never()).save(any());
        assertThat(event.isPublished()).isFalse();
    }
}
