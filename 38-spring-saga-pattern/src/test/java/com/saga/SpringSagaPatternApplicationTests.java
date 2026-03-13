package com.saga;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@EmbeddedKafka(
        partitions = 1,
        topics = {"order-created", "payment-result", "inventory-result",
                  "shipping-result", "order-cancelled"},
        brokerProperties = {"listeners=PLAINTEXT://localhost:${random.port}",
                            "port=0"})
@TestPropertySource(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.auto-offset-reset=earliest"
})
@DirtiesContext
class SpringSagaPatternApplicationTests {

    @Test
    void contextLoads() {
    }
}
