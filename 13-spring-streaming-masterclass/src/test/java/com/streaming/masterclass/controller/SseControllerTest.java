package com.streaming.masterclass.controller;

import com.streaming.masterclass.domain.MetricDataPoint;
import com.streaming.masterclass.domain.Notification;
import com.streaming.masterclass.domain.StockPrice;
import com.streaming.masterclass.service.MetricsStreamService;
import com.streaming.masterclass.service.NotificationService;
import com.streaming.masterclass.service.StockPriceService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Tests for the SSE controller.
 * Demonstrates: WebTestClient SSE consumption with .returnResult() and bodyFlux.
 */
@WebFluxTest(SseController.class)
@Import(com.streaming.masterclass.config.SecurityConfig.class)
class SseControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private StockPriceService stockPriceService;

    @MockBean
    private MetricsStreamService metricsStreamService;

    @MockBean
    private NotificationService notificationService;

    @Test
    @DisplayName("GET /sse/heartbeat emits ping events")
    void heartbeat_emitsEvents() {
        List<String> events = webTestClient
                .get().uri("/sse/heartbeat")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isOk()
                .returnResult(String.class)
                .getResponseBody()
                .take(3)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(events).isNotNull();
    }

    @Test
    @DisplayName("GET /sse/stocks streams stock prices as SSE")
    void stocks_streamsEvents() {
        StockPrice aapl = new StockPrice("AAPL", new BigDecimal("175.50"),
                new BigDecimal("1.20"), 0.69, 100000L);

        when(stockPriceService.streamAllPrices(any(Duration.class)))
                .thenReturn(Flux.just(aapl, aapl).delayElements(Duration.ofMillis(50)));

        List<StockPrice> prices = webTestClient
                .get().uri("/sse/stocks")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isOk()
                .returnResult(StockPrice.class)
                .getResponseBody()
                .take(2)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(prices).hasSize(2);
        assertThat(prices.get(0).getSymbol()).isEqualTo("AAPL");
    }

    @Test
    @DisplayName("GET /sse/stocks/{symbol} streams prices for specific symbol")
    void stocksBySymbol_streamsEvents() {
        StockPrice msft = new StockPrice("MSFT", new BigDecimal("380.00"),
                new BigDecimal("2.50"), 0.66, 50000L);

        when(stockPriceService.streamSymbol(eq("MSFT"), any(Duration.class)))
                .thenReturn(Flux.just(msft));

        List<StockPrice> prices = webTestClient
                .get().uri("/sse/stocks/MSFT")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isOk()
                .returnResult(StockPrice.class)
                .getResponseBody()
                .take(1)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(prices).hasSize(1);
        assertThat(prices.get(0).getSymbol()).isEqualTo("MSFT");
    }

    @Test
    @DisplayName("GET /sse/metrics streams metric data points")
    void metrics_streamsEvents() {
        MetricDataPoint cpu = new MetricDataPoint("cpu.usage", 45.5, "%");

        when(metricsStreamService.streamAllMetrics(any(Duration.class)))
                .thenReturn(Flux.just(cpu, cpu));

        List<MetricDataPoint> metrics = webTestClient
                .get().uri("/sse/metrics")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isOk()
                .returnResult(MetricDataPoint.class)
                .getResponseBody()
                .take(2)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(metrics).hasSize(2);
        assertThat(metrics.get(0).getMetricName()).isEqualTo("cpu.usage");
    }

    @Test
    @DisplayName("GET /sse/notifications/{userId} streams user notifications")
    void notifications_streamsForUser() {
        Notification notif = new Notification("n1", "Test", "Hello", Notification.Priority.HIGH, "user1");

        Sinks.Many<Notification> sink = Sinks.many().replay().limit(1);
        sink.tryEmitNext(notif);

        when(notificationService.getNotificationsForUser("user1"))
                .thenReturn(Flux.just(notif));

        List<Notification> received = webTestClient
                .get().uri("/sse/notifications/user1")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isOk()
                .returnResult(Notification.class)
                .getResponseBody()
                .take(1)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(received).hasSize(1);
        assertThat(received.get(0).getTitle()).isEqualTo("Test");
    }
}
