package com.streaming.masterclass.service;

import com.streaming.masterclass.domain.ChatMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for ChatService.
 *
 * Covers:
 *  - Sinks.many().replay() — late subscribers receive history
 *  - join / leave system messages
 *  - Multi-room isolation
 */
class ChatServiceTest {

    private ChatService chatService;

    @BeforeEach
    void setUp() {
        chatService = new ChatService();
    }

    @Test
    @DisplayName("sendMessage — subscriber receives sent message")
    void sendMessage_deliveredToSubscriber() {
        ChatMessage msg = ChatMessage.chat("room1", "alice", "Hello!");

        StepVerifier.create(
                chatService.getMessages("room1").take(1)
                           .doOnSubscribe(s -> chatService.sendMessage(msg))
        )
        .expectNextMatches(m -> m.getContent().equals("Hello!") && m.getSender().equals("alice"))
        .expectComplete()
        .verify(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("join — emits JOIN system message to room")
    void join_emitsSystemMessage() {
        StepVerifier.create(
                chatService.getMessages("room2").take(1)
                           .doOnSubscribe(s -> chatService.join("room2", "bob"))
        )
        .expectNextMatches(m -> m.getType() == ChatMessage.Type.JOIN
                              && m.getSender().equals("bob"))
        .expectComplete()
        .verify(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("leave — emits LEAVE system message to room")
    void leave_emitsSystemMessage() {
        StepVerifier.create(
                chatService.getMessages("room3").take(1)
                           .doOnSubscribe(s -> chatService.leave("room3", "carol"))
        )
        .expectNextMatches(m -> m.getType() == ChatMessage.Type.LEAVE
                              && m.getSender().equals("carol"))
        .expectComplete()
        .verify(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("late subscriber receives replayed messages (replay buffer)")
    void lateSubscriber_receivesReplayedMessages() {
        // Send 3 messages to room4 BEFORE subscribing (tests replay)
        chatService.sendMessage(ChatMessage.chat("room4", "alice", "msg1"));
        chatService.sendMessage(ChatMessage.chat("room4", "alice", "msg2"));
        chatService.sendMessage(ChatMessage.chat("room4", "alice", "msg3"));

        // Late subscriber should still get them via replay
        List<ChatMessage> received = chatService.getMessages("room4")
                .take(3)
                .collectList()
                .block(Duration.ofSeconds(3));

        assertThat(received).hasSize(3);
        assertThat(received.get(0).getContent()).isEqualTo("msg1");
        assertThat(received.get(1).getContent()).isEqualTo("msg2");
        assertThat(received.get(2).getContent()).isEqualTo("msg3");
    }

    @Test
    @DisplayName("multiple messages received in order")
    void multipleMessages_receivedInOrder() {
        chatService.sendMessage(ChatMessage.chat("ordered", "user1", "first"));
        chatService.sendMessage(ChatMessage.chat("ordered", "user1", "second"));
        chatService.sendMessage(ChatMessage.chat("ordered", "user1", "third"));

        List<ChatMessage> msgs = chatService.getMessages("ordered")
                .take(3).collectList().block(Duration.ofSeconds(3));

        assertThat(msgs).hasSize(3);
        assertThat(msgs.get(0).getContent()).isEqualTo("first");
        assertThat(msgs.get(1).getContent()).isEqualTo("second");
        assertThat(msgs.get(2).getContent()).isEqualTo("third");
    }

    @Test
    @DisplayName("rooms are isolated — messages don't leak across rooms")
    void rooms_areIsolated() {
        chatService.sendMessage(ChatMessage.chat("roomA", "user", "message-for-A"));

        // roomB should not receive roomA's message; take(1) with timeout should timeout/empty
        List<ChatMessage> received = chatService.getMessages("roomB")
                .take(1)
                .timeout(Duration.ofMillis(300))
                .onErrorReturn(ChatMessage.system("timeout", "no message"))
                .collectList()
                .block(Duration.ofSeconds(2));

        // Either empty or the timeout system message
        assertThat(received).allMatch(m ->
                m.getRoomId().equals("roomB") || m.getContent().equals("no message"));
    }

    @Test
    @DisplayName("getActiveRoomCount increments as rooms are created")
    void getActiveRoomCount_incrementsPerRoom() {
        chatService.getMessages("r1");
        chatService.getMessages("r2");
        chatService.getMessages("r3");
        assertThat(chatService.getActiveRoomCount()).isGreaterThanOrEqualTo(3);
    }
}
