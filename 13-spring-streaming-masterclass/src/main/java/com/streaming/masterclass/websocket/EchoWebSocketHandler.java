package com.streaming.masterclass.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;

/**
 * Simple echo WebSocket — reflects every received message back to the sender.
 *
 * Demonstrates:
 *  - Bidirectional WebSocket with session.receive() and session.send()
 *  - WebSocketMessage payload handling
 *  - Simplest possible WebSocket pattern
 */
@Component
public class EchoWebSocketHandler implements WebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(EchoWebSocketHandler.class);

    @Override
    public Mono<Void> handle(WebSocketSession session) {
        log.info("Echo WS session opened: {}", session.getId());

        return session.send(
                session.receive()
                        .map(WebSocketMessage::getPayloadAsText)
                        .doOnNext(msg -> log.debug("Echo: {}", msg))
                        .map(text -> "ECHO: " + text)
                        .map(session::textMessage)
        ).doFinally(sig ->
                log.info("Echo WS session closed: {} ({})", session.getId(), sig)
        );
    }
}
