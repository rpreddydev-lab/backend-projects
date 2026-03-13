package com.streaming.masterclass.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.streaming.masterclass.domain.ChatMessage;
import com.streaming.masterclass.service.ChatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;

/**
 * WebSocket handler for the chat room feature.
 *
 * Demonstrates:
 *  - Reactive WebSocketHandler
 *  - WebSocketSession.receive() — inbound stream
 *  - WebSocketSession.send() — outbound stream
 *  - Sinks-backed broadcast (ChatService)
 *  - Clean session lifecycle (join/leave events)
 */
@Component
public class ChatWebSocketHandler implements WebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ChatWebSocketHandler.class);

    private final ChatService chatService;
    private final ObjectMapper objectMapper;

    public ChatWebSocketHandler(ChatService chatService, ObjectMapper objectMapper) {
        this.chatService = chatService;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> handle(WebSocketSession session) {
        // Extract roomId and username from query params (default to "general" / sessionId)
        String query = session.getHandshakeInfo().getUri().getQuery();
        String roomId   = extractParam(query, "room",     "general");
        String username = extractParam(query, "username", session.getId().substring(0, 8));

        log.info("WS CHAT: {} joined room {} (session={})", username, roomId, session.getId());
        chatService.join(roomId, username);

        // Inbound: deserialise message text → ChatMessage → publish to room
        Mono<Void> inbound = session.receive()
                .map(WebSocketMessage::getPayloadAsText)
                .flatMap(text -> parseMessage(text, roomId, username))
                .doOnNext(chatService::sendMessage)
                .doOnError(e -> log.error("WS CHAT error: {}", e.getMessage()))
                .then()
                .doFinally(sig -> {
                    log.info("WS CHAT: {} left room {} ({})", username, roomId, sig);
                    chatService.leave(roomId, username);
                });

        // Outbound: subscribe to room messages, serialise to text
        Mono<Void> outbound = session.send(
                chatService.getMessages(roomId)
                        .map(msg -> toJson(msg))
                        .map(session::textMessage)
        );

        return Mono.zip(inbound, outbound).then();
    }

    private Mono<ChatMessage> parseMessage(String text, String roomId, String username) {
        try {
            ChatMessage msg = objectMapper.readValue(text, ChatMessage.class);
            // Override roomId and sender from session context
            msg.setRoomId(roomId);
            msg.setSender(username);
            return Mono.just(msg);
        } catch (JsonProcessingException e) {
            // Simple text → wrap as CHAT message
            return Mono.just(ChatMessage.chat(roomId, username, text));
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "{\"error\":\"serialisation failed\"}";
        }
    }

    private String extractParam(String query, String name, String defaultValue) {
        if (query == null) return defaultValue;
        for (String part : query.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equals(name)) return kv[1];
        }
        return defaultValue;
    }
}
