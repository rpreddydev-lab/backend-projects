package com.websocket.handler;

import com.websocket.model.UserSession;
import com.websocket.service.SessionRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.security.Principal;

/**
 * Raw WebSocket handler (no STOMP framing) registered at {@code /raw-ws}.
 *
 * <p>Demonstrates:
 * <ul>
 *   <li>Session lifecycle: afterConnectionEstablished / afterConnectionClosed</li>
 *   <li>Message echoing with sender prefix</li>
 *   <li>Session registry integration</li>
 *   <li>Heartbeat echo: pong response to "ping"</li>
 * </ul>
 */
@Component
public class RawWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(RawWebSocketHandler.class);

    private final SessionRegistry sessionRegistry;

    public RawWebSocketHandler(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String username = resolveUsername(session);
        String ip = resolveIp(session);
        sessionRegistry.register(new UserSession(session.getId(), username, ip));
        log.info("Raw WS connected: sessionId={}, user={}", session.getId(), username);
        try {
            session.sendMessage(new TextMessage("Welcome " + username + "! Session: " + session.getId()));
        } catch (IOException e) {
            log.error("Failed to send welcome message", e);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        String payload = message.getPayload();
        sessionRegistry.touch(session.getId());
        log.debug("Raw WS message from {}: {}", session.getId(), payload);

        if ("ping".equalsIgnoreCase(payload.trim())) {
            session.sendMessage(new TextMessage("pong"));
            return;
        }

        // Echo back with sender prefix
        String username = resolveUsername(session);
        session.sendMessage(new TextMessage("[" + username + "]: " + payload));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessionRegistry.unregister(session.getId());
        log.info("Raw WS disconnected: sessionId={}, status={}", session.getId(), status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        log.error("Raw WS transport error for session {}: {}", session.getId(), exception.getMessage());
        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    @Override
    public boolean supportsPartialMessages() {
        return false;
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private String resolveUsername(WebSocketSession session) {
        Principal principal = session.getPrincipal();
        return (principal != null) ? principal.getName() : "anonymous";
    }

    private String resolveIp(WebSocketSession session) {
        if (session.getRemoteAddress() != null) {
            return session.getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }
}
