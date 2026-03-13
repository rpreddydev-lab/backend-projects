package com.streaming.masterclass.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.streaming.masterclass.service.StockPriceService;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Streams live stock prices to WebSocket clients.
 *
 * Demonstrates:
 *  - Push-only WebSocket (server → client only)
 *  - Flux.interval-based streaming over WebSocket
 *  - Automatic cleanup when client disconnects
 */
@Component
public class StockTickerWebSocketHandler implements WebSocketHandler {

    private final StockPriceService stockPriceService;
    private final ObjectMapper objectMapper;

    public StockTickerWebSocketHandler(StockPriceService stockPriceService,
                                       ObjectMapper objectMapper) {
        this.stockPriceService = stockPriceService;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> handle(WebSocketSession session) {
        // Client can optionally specify a symbol via query param
        String query  = session.getHandshakeInfo().getUri().getQuery();
        String symbol = extractSymbol(query);

        var priceFlux = (symbol != null)
                ? stockPriceService.streamSymbol(symbol, Duration.ofMillis(500))
                : stockPriceService.streamAllPrices(Duration.ofSeconds(1));

        return session.send(
                priceFlux
                        .map(price -> {
                            try {
                                return objectMapper.writeValueAsString(price);
                            } catch (JsonProcessingException e) {
                                return "{}";
                            }
                        })
                        .map(session::textMessage)
                        .takeUntilOther(session.receive().then())  // stop when client disconnects
        );
    }

    private String extractSymbol(String query) {
        if (query == null) return null;
        for (String part : query.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equals("symbol")) return kv[1].toUpperCase();
        }
        return null;
    }
}
