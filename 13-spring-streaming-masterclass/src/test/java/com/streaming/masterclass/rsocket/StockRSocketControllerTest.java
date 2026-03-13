package com.streaming.masterclass.rsocket;

import com.streaming.masterclass.domain.Notification;
import com.streaming.masterclass.domain.StockPrice;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.rsocket.RSocketRequester;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for StockRSocketController.
 *
 * Demonstrates all four RSocket interaction patterns:
 *  1. Request-Response
 *  2. Request-Stream
 *  3. Fire-and-Forget
 *  4. Request-Channel
 *
 * Uses @SpringBootTest to start a real server on a random RSocket port.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StockRSocketControllerTest {

    @Autowired
    private RSocketRequester.Builder requesterBuilder;

    @Value("${local.rsocket.server.port}")
    private int rSocketPort;

    // -------------------------------------------------------------------------
    // 1. Request–Response
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Request-Response: ping returns pong")
    void ping_returnsString() {
        RSocketRequester requester = buildRequester();

        String response = requester
                .route("ping")
                .data("ping")
                .retrieveMono(String.class)
                .block(Duration.ofSeconds(5));

        assertThat(response).contains("pong");
    }

    @Test
    @DisplayName("Request-Response: stock price for AAPL")
    void requestResponse_stockPrice_forKnownSymbol() {
        RSocketRequester requester = buildRequester();

        StockPrice price = requester
                .route("stocks.price.AAPL")
                .retrieveMono(StockPrice.class)
                .block(Duration.ofSeconds(5));

        assertThat(price).isNotNull();
        assertThat(price.getSymbol()).isEqualTo("AAPL");
        assertThat(price.getPrice()).isPositive();
    }

    @Test
    @DisplayName("Request-Response: stocks.info returns metadata map")
    void requestResponse_stocksInfo() {
        RSocketRequester requester = buildRequester();

        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> info = requester
                .route("stocks.info")
                .retrieveMono(java.util.Map.class)
                .block(Duration.ofSeconds(5));

        assertThat(info).isNotNull();
        assertThat(info).containsKey("symbols");
    }

    // -------------------------------------------------------------------------
    // 2. Request–Stream
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Request-Stream: stream 3 prices for MSFT")
    void requestStream_stockPrices_forSymbol() {
        RSocketRequester requester = buildRequester();

        List<StockPrice> prices = requester
                .route("stocks.stream.MSFT")
                .retrieveFlux(StockPrice.class)
                .take(3)
                .collectList()
                .block(Duration.ofSeconds(10));

        assertThat(prices).hasSize(3);
        assertThat(prices).allSatisfy(p -> {
            assertThat(p.getSymbol()).isEqualTo("MSFT");
            assertThat(p.getPrice()).isPositive();
        });
    }

    @Test
    @DisplayName("Request-Stream: stream all stocks emits multiple symbols")
    void requestStream_allStocks_emitsMultipleSymbols() {
        RSocketRequester requester = buildRequester();

        List<StockPrice> prices = requester
                .route("stocks.stream.all")
                .retrieveFlux(StockPrice.class)
                .take(5)
                .collectList()
                .block(Duration.ofSeconds(10));

        assertThat(prices).hasSize(5);
        assertThat(prices).allSatisfy(p -> assertThat(p.getSymbol()).isNotBlank());
    }

    // -------------------------------------------------------------------------
    // 3. Fire-and-Forget
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Fire-and-Forget: send notification completes without error")
    void fireAndForget_sendNotification() {
        RSocketRequester requester = buildRequester();

        Notification notification = new Notification(
                "test-id", "Test Alert", "Test body",
                Notification.Priority.HIGH, "user123");

        StepVerifier.create(
                requester.route("notifications.send")
                         .data(notification)
                         .send()
        )
        .expectComplete()
        .verify(Duration.ofSeconds(5));
    }

    // -------------------------------------------------------------------------
    // 4. Request–Channel
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Request-Channel: send symbols, receive price streams")
    void requestChannel_symbolsToStockPrices() {
        RSocketRequester requester = buildRequester();

        // Send 2 symbols; each produces 5 ticks = 10 total
        Flux<String> symbolStream = Flux.just("AAPL", "TSLA");

        List<StockPrice> prices = requester
                .route("stocks.channel")
                .data(symbolStream, String.class)
                .retrieveFlux(StockPrice.class)
                .take(10)
                .collectList()
                .block(Duration.ofSeconds(15));

        assertThat(prices).hasSize(10);
        assertThat(prices).allSatisfy(p -> assertThat(p.getPrice()).isPositive());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private RSocketRequester buildRequester() {
        return requesterBuilder
                .tcp("localhost", rSocketPort);
    }
}
