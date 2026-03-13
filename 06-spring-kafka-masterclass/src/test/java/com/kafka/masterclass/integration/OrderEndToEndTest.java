package com.kafka.masterclass.integration;

import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import com.kafka.masterclass.service.OrderProcessingService;
import com.kafka.masterclass.service.OrderService;
import com.kafka.masterclass.dto.CreateOrderRequest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/**
 * End-to-End Integration Tests — REST API → Kafka → Consumer
 *
 * Starts a full Spring Boot context on a random port.
 * Uses EmbeddedKafka (no external broker needed).
 * Uses RestAssured for HTTP assertions.
 *
 * Flow tested:
 *  POST /api/orders → producer → topic → consumer → OrderProcessingService
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EmbeddedKafka(
        partitions = 3,
        topics = {
            "orders-test", "orders.dlq-test", "orders.retry-test",
            "notifications-test", "payments-test", "payments.dlq-test",
            "inventory-test", "audit-test", "order-aggregated-test",
            "user-events-test"
        },
        brokerProperties = {
            "auto.create.topics.enable=true",
            "offsets.topic.replication.factor=1",
            "transaction.state.log.replication.factor=1",
            "transaction.state.log.min.isr=1"
        }
)
@ActiveProfiles("test")
@TestPropertySource(
        locations = "classpath:application-test.properties",
        properties = {"spring.kafka.streams.application-id=test-streams-e2e"}
)
@DirtiesContext
class OrderEndToEndTest {

    @LocalServerPort
    private int port;

    @MockBean
    private OrderProcessingService orderProcessingService;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @Test
    @DisplayName("POST /api/orders returns 202 Accepted with orderId")
    void shouldAcceptOrderViaRestApi() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "customerId": "C001",
                          "productId": "LAPTOP",
                          "quantity": 1,
                          "price": 1299.99,
                          "region": "us-east"
                        }
                        """)
        .when()
                .post("/api/orders")
        .then()
                .statusCode(202)
                .body("success",  equalTo(true))
                .body("data",     notNullValue())
                .body("message",  containsString("queued"));
    }

    @Test
    @DisplayName("POST /api/orders/sync returns 200 with offset info")
    void shouldPublishOrderSyncAndReturnOffset() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "customerId": "C002",
                          "productId": "TABLET",
                          "quantity": 2,
                          "price": 499.00
                        }
                        """)
        .when()
                .post("/api/orders/sync")
        .then()
                .statusCode(200)
                .body("success", equalTo(true))
                .body("message", containsString("offset"));
    }

    @Test
    @DisplayName("Validation: missing customerId returns 400 Bad Request")
    void shouldRejectInvalidOrderRequest() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "productId": "LAPTOP",
                          "quantity": 1,
                          "price": 999.00
                        }
                        """)
        .when()
                .post("/api/orders")
        .then()
                .statusCode(400)
                .body("success", equalTo(false))
                .body("message", containsString("customerId"));
    }

    @Test
    @DisplayName("Validation: negative quantity returns 400 Bad Request")
    void shouldRejectNegativeQuantity() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "customerId": "C001",
                          "productId": "LAPTOP",
                          "quantity": -1,
                          "price": 999.00
                        }
                        """)
        .when()
                .post("/api/orders")
        .then()
                .statusCode(400)
                .body("success", equalTo(false));
    }

    @Test
    @DisplayName("GET /api/orders/dlq returns DLQ records list")
    void shouldReturnDlqRecords() {
        given()
        .when()
                .get("/api/orders/dlq")
        .then()
                .statusCode(200)
                .body("success", equalTo(true))
                .body("data",    notNullValue());
    }

    @Test
    @DisplayName("Full flow: REST publish → Kafka → Consumer processes order")
    void shouldPublishAndConsumeOrderEndToEnd() throws InterruptedException {
        // Set up a latch to detect when OrderProcessingService is called
        CountDownLatch latch = new CountDownLatch(1);
        doAnswer(inv -> { latch.countDown(); return null; })
                .when(orderProcessingService).process(any(OrderEvent.class));

        // WHEN — publish via REST API
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "customerId": "E2E-CUSTOMER",
                          "productId": "E2E-PRODUCT",
                          "quantity": 3,
                          "price": 299.99,
                          "region": "eu-central"
                        }
                        """)
        .when()
                .post("/api/orders")
        .then()
                .statusCode(202);

        // THEN — consumer should process within 20 seconds
        boolean consumed = latch.await(20, TimeUnit.SECONDS);
        assertThat(consumed).as("Consumer should process the order end-to-end").isTrue();
    }
}
