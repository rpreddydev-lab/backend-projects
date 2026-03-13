package com.streaming.masterclass.config;

import com.streaming.masterclass.websocket.ChatWebSocketHandler;
import com.streaming.masterclass.websocket.EchoWebSocketHandler;
import com.streaming.masterclass.websocket.StockTickerWebSocketHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.reactive.handler.SimpleUrlHandlerMapping;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.server.support.WebSocketHandlerAdapter;

import java.util.Map;

/**
 * WebSocket configuration for reactive WebSocket handlers.
 *
 * Demonstrates:
 *  - SimpleUrlHandlerMapping for path routing
 *  - WebSocketHandlerAdapter for reactive WebSocket sessions
 *  - Multiple WebSocket endpoints (/ws/chat, /ws/stocks, /ws/echo)
 */
@Configuration
public class WebSocketConfig {

    @Bean
    public HandlerMapping webSocketHandlerMapping(
            ChatWebSocketHandler chatHandler,
            StockTickerWebSocketHandler stockHandler,
            EchoWebSocketHandler echoHandler) {

        Map<String, WebSocketHandler> urlMap = Map.of(
                "/ws/chat",   chatHandler,
                "/ws/stocks", stockHandler,
                "/ws/echo",   echoHandler
        );

        SimpleUrlHandlerMapping mapping = new SimpleUrlHandlerMapping();
        mapping.setUrlMap(urlMap);
        mapping.setOrder(-1); // Higher priority than default
        return mapping;
    }

    @Bean
    public WebSocketHandlerAdapter handlerAdapter() {
        return new WebSocketHandlerAdapter();
    }
}
