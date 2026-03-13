package com.websocket.service;

import com.websocket.model.ChatMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link ChatService}.
 */
@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Mock
    private RedisMessagePublisher redisPublisher;

    private ChatService chatService;

    @BeforeEach
    void setUp() {
        chatService = new ChatService(messagingTemplate, Optional.of(redisPublisher));
    }

    @Test
    void processMessage_broadcastsToTopic() {
        ChatMessage msg = new ChatMessage(ChatMessage.Type.CHAT, "Hello!", "alice", "general");
        chatService.processMessage(msg);

        verify(messagingTemplate).convertAndSend(eq("/topic/chat/general"), eq(msg));
    }

    @Test
    void processMessage_publishesToRedis() {
        ChatMessage msg = new ChatMessage(ChatMessage.Type.CHAT, "Hi!", "bob", "tech");
        chatService.processMessage(msg);

        verify(redisPublisher).publishChatMessage(msg);
    }

    @Test
    void processMessage_defaultsRoomToGeneral_whenNull() {
        ChatMessage msg = new ChatMessage(ChatMessage.Type.CHAT, "Hey", "alice", null);
        chatService.processMessage(msg);

        assertThat(msg.getRoom()).isEqualTo("general");
        verify(messagingTemplate).convertAndSend(eq("/topic/chat/general"), eq(msg));
    }

    @Test
    void processMessage_storesInHistory() {
        ChatMessage msg = new ChatMessage(ChatMessage.Type.CHAT, "Stored!", "carol", "history-room");
        chatService.processMessage(msg);

        List<ChatMessage> history = chatService.getHistory("history-room");
        assertThat(history).hasSize(1)
                .first()
                .extracting(ChatMessage::getContent)
                .isEqualTo("Stored!");
    }

    @Test
    void getHistory_emptyRoom_returnsEmptyList() {
        List<ChatMessage> history = chatService.getHistory("nonexistent");
        assertThat(history).isEmpty();
    }

    @Test
    void broadcastPresence_join_addsToMembers() {
        chatService.broadcastPresence(ChatMessage.Type.JOIN, "alice", "lobby");

        List<String> members = chatService.getMembers("lobby");
        assertThat(members).contains("alice");
    }

    @Test
    void broadcastPresence_leave_removesFromMembers() {
        chatService.broadcastPresence(ChatMessage.Type.JOIN, "alice", "lobby");
        chatService.broadcastPresence(ChatMessage.Type.LEAVE, "alice", "lobby");

        List<String> members = chatService.getMembers("lobby");
        assertThat(members).doesNotContain("alice");
    }

    @Test
    void broadcastPresence_sendsPresenceMessage() {
        chatService.broadcastPresence(ChatMessage.Type.JOIN, "alice", "lobby");

        ArgumentCaptor<ChatMessage> captor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/chat/lobby"), captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(ChatMessage.Type.JOIN);
        assertThat(captor.getValue().getSender()).isEqualTo("alice");
    }

    @Test
    void getMembers_unknownRoom_returnsEmptyList() {
        assertThat(chatService.getMembers("no-such-room")).isEmpty();
    }

    @Test
    void history_cappedAtMaxSize() {
        // Insert 55 messages — history should be capped at 50
        for (int i = 0; i < 55; i++) {
            chatService.processMessage(
                    new ChatMessage(ChatMessage.Type.CHAT, "msg-" + i, "user", "capped"));
        }
        assertThat(chatService.getHistory("capped")).hasSize(50);
    }

    @Test
    void history_isUnmodifiable() {
        chatService.processMessage(new ChatMessage(ChatMessage.Type.CHAT, "x", "u", "room"));
        List<ChatMessage> history = chatService.getHistory("room");
        assertThatThrownBy(() -> history.clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
