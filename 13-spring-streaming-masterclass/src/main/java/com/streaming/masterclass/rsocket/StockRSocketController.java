package com.streaming.masterclass.rsocket;

import com.streaming.masterclass.domain.Notification;
import com.streaming.masterclass.domain.StockPrice;
import com.streaming.masterclass.service.NotificationService;
import com.streaming.masterclass.service.StockPriceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;

/**
 * RSocket controller demonstrating all four RSocket interaction models:
 *
 *  1. Request–Response   : single request → single response
 *  2. Request–Stream     : single request → many responses (Flux)
 *  3. Fire-and-Forget    : single request → no response (Mono<Void>)
 *  4. Request–Channel    : many requests → many responses (Flux → Flux)
 */
@Controller
public class StockRSocketController {

    private static final Logger log = LoggerFactory.getLogger(StockRSocketController.class);

    private final StockPriceService stockPriceService;
    private final NotificationService notificationService;

    public StockRSocketController(StockPriceService stockPriceService,
                                  NotificationService notificationService) {
        this.stockPriceService = stockPriceService;
        this.notificationService = notificationService;
    }

    // ── 1. Request–Response ───────────────────────────────────────────────────

    /**
     * Client sends a symbol name, server returns the current price snapshot.
     * Route: stocks.price.{symbol}
     */
    @MessageMapping("stocks.price.{symbol}")
    public Mono<StockPrice> getCurrentPrice(@DestinationVariable String symbol) {
        log.info("RSocket request-response: stocks.price.{}", symbol);
        return stockPriceService.getCurrentPrices()
                .filter(p -> p.getSymbol().equalsIgnoreCase(symbol))
                .next()
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Unknown symbol: " + symbol)));
    }

    /**
     * Ping-pong: client sends "ping", server replies "pong".
     * Route: ping
     */
    @MessageMapping("ping")
    public Mono<String> ping(@Payload String message) {
        log.info("RSocket ping: {}", message);
        return Mono.just("pong: " + message);
    }

    /**
     * Returns metadata about all available symbols.
     * Route: stocks.info
     */
    @MessageMapping("stocks.info")
    public Mono<Map<String, Object>> stockInfo() {
        return Mono.just(Map.of(
                "symbols", stockPriceService.getSymbols(),
                "count",   stockPriceService.getSymbols().size()
        ));
    }

    // ── 2. Request–Stream ─────────────────────────────────────────────────────

    /**
     * Client subscribes to a live price stream for a specific symbol.
     * Server streams prices every 500ms until client cancels.
     * Route: stocks.stream.{symbol}
     */
    @MessageMapping("stocks.stream.{symbol}")
    public Flux<StockPrice> streamStock(@DestinationVariable String symbol) {
        log.info("RSocket request-stream: stocks.stream.{}", symbol);
        return stockPriceService.streamSymbol(symbol.toUpperCase(), Duration.ofMillis(500));
    }

    /**
     * Streams all stock prices (all symbols, one tick = one event per symbol).
     * Route: stocks.stream.all
     */
    @MessageMapping("stocks.stream.all")
    public Flux<StockPrice> streamAllStocks() {
        return stockPriceService.streamAllPrices(Duration.ofSeconds(1));
    }

    /**
     * Streams user notifications reactively.
     * Route: notifications.stream.{userId}
     */
    @MessageMapping("notifications.stream.{userId}")
    public Flux<Notification> streamNotifications(@DestinationVariable String userId) {
        log.info("RSocket notification stream for user: {}", userId);
        return notificationService.getNotificationsForUser(userId);
    }

    // ── 3. Fire-and-Forget ────────────────────────────────────────────────────

    /**
     * Client sends a notification request; server processes asynchronously with no response.
     * Route: notifications.send
     */
    @MessageMapping("notifications.send")
    public Mono<Void> sendNotification(@Payload Notification notification) {
        log.info("RSocket fire-and-forget: notification for user {}",
                notification.getTargetUserId());
        notificationService.notify(
                notification.getTargetUserId(),
                notification.getTitle(),
                notification.getBody(),
                notification.getPriority() != null ? notification.getPriority() : Notification.Priority.NORMAL
        );
        return Mono.empty();
    }

    // ── 4. Request–Channel ────────────────────────────────────────────────────

    /**
     * Bidirectional streaming: client sends symbol requests, server streams prices.
     * For each symbol name received, emit a batch of 5 price ticks.
     * Route: stocks.channel
     */
    @MessageMapping("stocks.channel")
    public Flux<StockPrice> stockChannel(Flux<String> symbols) {
        return symbols
                .doOnNext(sym -> log.info("RSocket channel: received symbol request: {}", sym))
                .flatMap(symbol ->
                        stockPriceService.streamSymbol(symbol.toUpperCase(), Duration.ofMillis(200))
                                .take(5) // return 5 ticks per symbol request
                );
    }
}
