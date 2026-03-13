package com.websocket.handler;

import com.websocket.model.UserSession;
import com.websocket.service.SessionRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.Principal;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link RawWebSocketHandler}.
 */
@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class RawWebSocketHandlerTest {

    @Mock
    private SessionRegistry sessionRegistry;

    @Mock
    private WebSocketSession session;

    private RawWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        handler = new RawWebSocketHandler(sessionRegistry);
        when(session.getId()).thenReturn("test-session-id");
        when(session.getRemoteAddress()).thenReturn(new InetSocketAddress("127.0.0.1", 8080));
    }

    @Test
    void afterConnectionEstablished_registersSession() throws Exception {
        when(session.getPrincipal()).thenReturn(() -> "alice");

        handler.afterConnectionEstablished(session);

        ArgumentCaptor<UserSession> captor = ArgumentCaptor.forClass(UserSession.class);
        verify(sessionRegistry).register(captor.capture());
        assertThat(captor.getValue().getSessionId()).isEqualTo("test-session-id");
        assertThat(captor.getValue().getUsername()).isEqualTo("alice");
    }

    @Test
    void afterConnectionEstablished_anonymousUser_registersWithAnonymous() throws Exception {
        when(session.getPrincipal()).thenReturn(null);

        handler.afterConnectionEstablished(session);

        ArgumentCaptor<UserSession> captor = ArgumentCaptor.forClass(UserSession.class);
        verify(sessionRegistry).register(captor.capture());
        assertThat(captor.getValue().getUsername()).isEqualTo("anonymous");
    }

    @Test
    void afterConnectionEstablished_sendsWelcomeMessage() throws Exception {
        when(session.getPrincipal()).thenReturn(() -> "alice");

        handler.afterConnectionEstablished(session);

        ArgumentCaptor<TextMessage> msgCaptor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(msgCaptor.capture());
        assertThat(msgCaptor.getValue().getPayload()).contains("Welcome alice");
    }

    @Test
    void handleTextMessage_ping_returnsPong() throws Exception {
        when(session.getPrincipal()).thenReturn(() -> "alice");

        handler.handleTextMessage(session, new TextMessage("ping"));

        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(captor.capture());
        assertThat(captor.getValue().getPayload()).isEqualTo("pong");
    }

    @Test
    void handleTextMessage_regularMessage_echosWithPrefix() throws Exception {
        when(session.getPrincipal()).thenReturn(() -> "bob");

        handler.handleTextMessage(session, new TextMessage("Hello World"));

        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(captor.capture());
        assertThat(captor.getValue().getPayload()).isEqualTo("[bob]: Hello World");
    }

    @Test
    void handleTextMessage_touchesSession() throws Exception {
        when(session.getPrincipal()).thenReturn(() -> "alice");

        handler.handleTextMessage(session, new TextMessage("hi"));

        verify(sessionRegistry).touch("test-session-id");
    }

    @Test
    void afterConnectionClosed_unregistersSession() throws Exception {
        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        verify(sessionRegistry).unregister("test-session-id");
    }

    @Test
    void handleTransportError_closesSession() throws Exception {
        when(session.isOpen()).thenReturn(true);

        handler.handleTransportError(session, new RuntimeException("Network error"));

        verify(session).close(CloseStatus.SERVER_ERROR);
    }

    @Test
    void handleTransportError_closedSession_doesNotCloseAgain() throws Exception {
        when(session.isOpen()).thenReturn(false);

        handler.handleTransportError(session, new RuntimeException("error"));

        verify(session, never()).close(any());
    }

    @Test
    void supportsPartialMessages_returnsFalse() {
        assertThat(handler.supportsPartialMessages()).isFalse();
    }
}
