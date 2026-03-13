package com.streaming.masterclass.controller;

import com.streaming.masterclass.domain.MetricDataPoint;
import com.streaming.masterclass.domain.Notification;
import com.streaming.masterclass.domain.StockPrice;
import com.streaming.masterclass.service.MetricsStreamService;
import com.streaming.masterclass.service.NotificationService;
import com.streaming.masterclass.service.StockPriceService;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Server-Sent Events (SSE) controller.
 *
 * Demonstrates:
 *  - text/event-stream content type for browser-native SSE
 *  - ServerSentEvent<T> wrapper for id/event/retry fields
 *  - Infinite streams (heartbeat, stock prices, metrics)
 *  - Per-user notification streams
 *  - Connection: keep-alive via Flux that never completes
 */
@RestController
@RequestMapping("/sse")
public class SseController {

    private final StockPriceService stockPriceService;
    private final MetricsStreamService metricsStreamService;
    private final NotificationService notificationService;

    private final AtomicLong eventCounter = new AtomicLong(0);

    public SseController(StockPriceService stockPriceService,
                         MetricsStreamService metricsStreamService,
                         NotificationService notificationService) {
        this.stockPriceService = stockPriceService;
        this.metricsStreamService = metricsStreamService;
        this.notificationService = notificationService;
    }

    /**
     * SSE: heartbeat ping every second.
     * Demonstrates: minimal SSE — client uses this to detect connection drops.
     *
     * GET /sse/heartbeat
     */
    @GetMapping(value = "/heartbeat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> heartbeat() {
        return Flux.interval(Duration.ofSeconds(1))
                .map(tick -> ServerSentEvent.<String>builder()
                        .id(String.valueOf(tick))
                        .event("heartbeat")
                        .data("ping-" + Instant.now().toEpochMilli())
                        .retry(Duration.ofSeconds(3))
                        .build());
    }

    /**
     * SSE: all stock prices (one event per symbol per second).
     * Demonstrates: mapping domain objects to ServerSentEvent wrappers.
     *
     * GET /sse/stocks
     */
    @GetMapping(value = "/stocks", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<StockPrice>> stockPrices() {
        return stockPriceService.streamAllPrices(Duration.ofSeconds(1))
                .map(price -> ServerSentEvent.<StockPrice>builder()
                        .id(String.valueOf(eventCounter.incrementAndGet()))
                        .event("stock-price")
                        .data(price)
                        .build());
    }

    /**
     * SSE: single symbol price stream.
     * GET /sse/stocks/{symbol}
     */
    @GetMapping(value = "/stocks/{symbol}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<StockPrice>> stockPriceBySymbol(@PathVariable String symbol) {
        return stockPriceService.streamSymbol(symbol.toUpperCase(), Duration.ofMillis(500))
                .map(price -> ServerSentEvent.<StockPrice>builder()
                        .id(String.valueOf(eventCounter.incrementAndGet()))
                        .event("stock-price")
                        .data(price)
                        .build());
    }

    /**
     * SSE: live system metrics (CPU, memory, request rate, error rate).
     * GET /sse/metrics
     */
    @GetMapping(value = "/metrics", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<MetricDataPoint>> systemMetrics() {
        return metricsStreamService.streamAllMetrics(Duration.ofSeconds(1))
                .map(m -> ServerSentEvent.<MetricDataPoint>builder()
                        .id(String.valueOf(eventCounter.incrementAndGet()))
                        .event(m.getMetricName())
                        .data(m)
                        .build());
    }

    /**
     * SSE: per-user notifications.
     * GET /sse/notifications/{userId}
     */
    @GetMapping(value = "/notifications/{userId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Notification>> userNotifications(@PathVariable String userId) {
        return notificationService.getNotificationsForUser(userId)
                .map(n -> ServerSentEvent.<Notification>builder()
                        .id(n.getId())
                        .event("notification")
                        .data(n)
                        .build());
    }

    /**
     * POST /sse/notifications/{userId}/send — trigger a notification (demo endpoint).
     */
    @PostMapping("/notifications/{userId}/send")
    public void sendNotification(@PathVariable String userId,
                                 @RequestParam(defaultValue = "Test") String title,
                                 @RequestParam(defaultValue = "Hello!") String body) {
        notificationService.notify(userId, title, body, Notification.Priority.NORMAL);
    }
}
