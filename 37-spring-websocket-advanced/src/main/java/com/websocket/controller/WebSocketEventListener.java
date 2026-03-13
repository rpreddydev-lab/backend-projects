package com.websocket.controller;

import com.websocket.interceptor.RateLimitChannelInterceptor;
import com.websocket.model.UserSession;
import com.websocket.service.ChatService;
import com.websocket.service.SessionRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;

import java.security.Principal;

/**
 * Listens to Spring's WebSocket session lifecycle events.
 *
 * <p>Manages the {@link SessionRegistry} and cleans up resources on disconnect.
 */
@Component
public class WebSocketEventListener {

    private static final Logger log = LoggerFactory.getLogger(WebSocketEventListener.class);

    private final SessionRegistry sessionRegistry;
    private final ChatService chatService;
    private final RateLimitChannelInterceptor rateLimiter;

    public WebSocketEventListener(SessionRegistry sessionRegistry,
                                   ChatService chatService,
                                   RateLimitChannelInterceptor rateLimiter) {
        this.sessionRegistry = sessionRegistry;
        this.chatService = chatService;
        this.rateLimiter = rateLimiter;
    }

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal principal = accessor.getUser();
        String sessionId = accessor.getSessionId();
        String username = principal != null ? principal.getName() : "anonymous";

        sessionRegistry.register(new UserSession(sessionId, username, "stomp"));
        log.info("STOMP session connected: sessionId={}, user={}", sessionId, username);
    }

    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        Principal principal = accessor.getUser();
        String username = principal != null ? principal.getName() : "anonymous";

        // Broadcast leave if user was in a room
        if (accessor.getSessionAttributes() != null) {
            String room = (String) accessor.getSessionAttributes().get("room");
            if (room != null) {
                chatService.broadcastPresence(
                        com.websocket.model.ChatMessage.Type.LEAVE, username, room);
            }
        }

        sessionRegistry.unregister(sessionId);
        rateLimiter.onSessionDisconnect(sessionId);
        log.info("STOMP session disconnected: sessionId={}, user={}", sessionId, username);
    }

    @EventListener
    public void handleSessionSubscribe(SessionSubscribeEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        log.debug("STOMP subscribe: sessionId={}, destination={}",
                accessor.getSessionId(), accessor.getDestination());
    }
}
