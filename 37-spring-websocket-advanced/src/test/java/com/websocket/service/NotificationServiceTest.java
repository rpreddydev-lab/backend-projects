package com.websocket.service;

import com.websocket.model.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link NotificationService}.
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Mock
    private RedisMessagePublisher redisPublisher;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(messagingTemplate, Optional.of(redisPublisher));
    }

    @Test
    void sendToUser_sendsToUserQueue() {
        notificationService.sendToUser("alice", "Alert", "Your order shipped", Notification.Level.INFO);

        verify(messagingTemplate).convertAndSendToUser(
                eq("alice"), eq("/queue/notifications"), any(Notification.class));
    }

    @Test
    void sendToUser_publishesToRedis() {
        notificationService.sendToUser("bob", "Warning", "Session expiring", Notification.Level.WARNING);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(redisPublisher).publishNotification(captor.capture());
        assertThat(captor.getValue().getTargetUser()).isEqualTo("bob");
        assertThat(captor.getValue().getLevel()).isEqualTo(Notification.Level.WARNING);
    }

    @Test
    void sendToUser_notificationHasCorrectFields() {
        notificationService.sendToUser("carol", "Title", "Body", Notification.Level.ERROR);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(messagingTemplate).convertAndSendToUser(eq("carol"), anyString(), captor.capture());

        Notification n = captor.getValue();
        assertThat(n.getTitle()).isEqualTo("Title");
        assertThat(n.getMessage()).isEqualTo("Body");
        assertThat(n.getLevel()).isEqualTo(Notification.Level.ERROR);
        assertThat(n.getId()).isNotBlank();
        assertThat(n.getTimestamp()).isNotNull();
    }

    @Test
    void broadcast_sendsToTopic() {
        notificationService.broadcast("System Update", "Maintenance tonight", Notification.Level.WARNING);

        verify(messagingTemplate).convertAndSend(
                eq("/topic/notifications"), any(Notification.class));
    }

    @Test
    void broadcast_notificationHasNullTargetUser() {
        notificationService.broadcast("Broadcast", "Hello everyone", Notification.Level.INFO);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(messagingTemplate).convertAndSend(anyString(), captor.capture());
        assertThat(captor.getValue().getTargetUser()).isNull();
    }

    @Test
    void broadcast_publishesToRedis() {
        notificationService.broadcast("Info", "Some info", Notification.Level.INFO);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(redisPublisher).publishNotification(captor.capture());
        assertThat(captor.getValue().getTargetUser()).isNull();
    }
}
