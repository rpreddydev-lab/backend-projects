package com.websocket.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.websocket.model.ChatMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;

/**
 * Integration tests using a real WebSocket STOMP client.
 *
 * <p>Redis is excluded — messages are broadcast directly via the in-memory broker
 * without going through Redis pub/sub.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.autoconfigure.exclude=" +
        "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration," +
        "org.springframework.boot.autoconfigure.data.redis.RedisReactiveAutoConfiguration"
})
class StompIntegrationTest {

    @LocalServerPort
    private int port;

    private WebSocketStompClient stompClient;
    private StompSession stompSession;

    @BeforeEach
    void setUp() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);

        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(converter);
        stompSession = stompClient.connectAsync(
                "ws://localhost:" + port + "/ws",
                new StompSessionHandlerAdapter() {}
        ).get(5, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() {
        if (stompSession != null && stompSession.isConnected()) {
            stompSession.disconnect();
        }
    }

    @Test
    void connect_establishesSession() {
        assertThat(stompSession.isConnected()).isTrue();
    }

    @Test
    void sendAndReceive_chatMessage_broadcastToTopic() throws Exception {
        BlockingQueue<ChatMessage> received = new ArrayBlockingQueue<>(1);

        stompSession.subscribe("/topic/chat/test-room", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessage.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((ChatMessage) payload);
            }
        });

        ChatMessage msg = new ChatMessage(ChatMessage.Type.CHAT, "Hello Integration!", "alice", "test-room");
        stompSession.send("/app/chat.send/test-room", msg);

        ChatMessage result = received.poll(5, TimeUnit.SECONDS);
        assertThat(result).isNotNull();
        assertThat(result.getContent()).isEqualTo("Hello Integration!");
        assertThat(result.getRoom()).isEqualTo("test-room");
    }

    @Test
    void joinRoom_broadcastsJoinMessage() throws Exception {
        BlockingQueue<ChatMessage> received = new ArrayBlockingQueue<>(5);

        stompSession.subscribe("/topic/chat/join-room", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessage.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((ChatMessage) payload);
            }
        });

        ChatMessage joinMsg = new ChatMessage(ChatMessage.Type.JOIN, "", "alice", "join-room");
        stompSession.send("/app/chat.join/join-room", joinMsg);

        ChatMessage result = received.poll(5, TimeUnit.SECONDS);
        assertThat(result).isNotNull();
        assertThat(result.getType()).isEqualTo(ChatMessage.Type.JOIN);
    }

    @Test
    void multipleMessages_deliveredInOrder() throws Exception {
        BlockingQueue<ChatMessage> received = new ArrayBlockingQueue<>(3);

        stompSession.subscribe("/topic/chat/order-room", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) { return ChatMessage.class; }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((ChatMessage) payload);
            }
        });

        // Wait for the STOMP SUBSCRIBE frame to reach the broker before sending.
        // Without this, messages sent in the tight loop below can arrive before
        // the subscription is registered, causing the consumer to miss msg-1.
        Thread.sleep(300);

        for (int i = 1; i <= 3; i++) {
            stompSession.send("/app/chat.send/order-room",
                    new ChatMessage(ChatMessage.Type.CHAT, "msg-" + i, "user", "order-room"));
            // Small delay ensures in-memory broker dispatches each message before the next is sent,
            // making sequential delivery deterministic in tests.
            Thread.sleep(50);
        }
        ChatMessage first = received.poll(5, TimeUnit.SECONDS);
        ChatMessage second = received.poll(5, TimeUnit.SECONDS);
        ChatMessage third = received.poll(5, TimeUnit.SECONDS);

        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        assertThat(third).isNotNull();
        assertThat(first.getContent()).isEqualTo("msg-1");
        assertThat(second.getContent()).isEqualTo("msg-2");
        assertThat(third.getContent()).isEqualTo("msg-3");
    }
}
