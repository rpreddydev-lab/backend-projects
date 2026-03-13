package com.websocket.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.websocket.model.ChatMessage;
import com.websocket.model.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link RedisMessageSubscriber}.
 */
@ExtendWith(MockitoExtension.class)
class RedisMessageSubscriberTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    private RedisMessageSubscriber subscriber;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        subscriber = new RedisMessageSubscriber(messagingTemplate, objectMapper);
    }

    @Test
    void onChatMessage_forwardsToTopic() throws Exception {
        ChatMessage msg = new ChatMessage(ChatMessage.Type.CHAT, "Hello Redis", "alice", "general");
        String json = objectMapper.writeValueAsString(msg);

        subscriber.onChatMessage(json);

        verify(messagingTemplate).convertAndSend(eq("/topic/chat/general"), any(ChatMessage.class));
    }

    @Test
    void onChatMessage_nullRoom_usesGeneralTopic() throws Exception {
        ChatMessage msg = new ChatMessage(ChatMessage.Type.CHAT, "No room", "alice", null);
        String json = objectMapper.writeValueAsString(msg);

        subscriber.onChatMessage(json);

        verify(messagingTemplate).convertAndSend(eq("/topic/chat/general"), any(ChatMessage.class));
    }

    @Test
    void onChatMessage_invalidJson_doesNotThrow() {
        assertThatCode(() -> subscriber.onChatMessage("not-json")).doesNotThrowAnyException();
    }

    @Test
    void onNotification_userTargeted_sendsToUser() throws Exception {
        Notification notification = new Notification("n1", "Title", "Body",
                Notification.Level.INFO, "bob");
        String json = objectMapper.writeValueAsString(notification);

        subscriber.onNotification(json);

        verify(messagingTemplate).convertAndSendToUser(
                eq("bob"), eq("/queue/notifications"), any(Notification.class));
    }

    @Test
    void onNotification_broadcast_sendsToTopic() throws Exception {
        Notification notification = new Notification("n2", "Broadcast", "Hello",
                Notification.Level.INFO, null);
        String json = objectMapper.writeValueAsString(notification);

        subscriber.onNotification(json);

        verify(messagingTemplate).convertAndSend(
                eq("/topic/notifications"), any(Notification.class));
    }

    @Test
    void onNotification_invalidJson_doesNotThrow() {
        assertThatCode(() -> subscriber.onNotification("bad-json")).doesNotThrowAnyException();
    }

    @Test
    void onChatMessage_correctRoomRouting() throws Exception {
        ChatMessage msg = new ChatMessage(ChatMessage.Type.CHAT, "Tech chat", "dev", "tech");
        String json = objectMapper.writeValueAsString(msg);

        subscriber.onChatMessage(json);

        ArgumentCaptor<ChatMessage> captor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/chat/tech"), captor.capture());
        assertThat(captor.getValue().getContent()).isEqualTo("Tech chat");
    }
}
