package com.outbox;

import com.outbox.service.OrderService;
import com.outbox.service.OutboxEventPoller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class SpringOutboxPatternApplicationTests {

    @Autowired OrderService orderService;
    @Autowired OutboxEventPoller outboxEventPoller;

    @Test
    @DisplayName("Application context loads — OrderService and OutboxEventPoller are wired")
    void contextLoads() {
        assertThat(orderService).isNotNull();
        assertThat(outboxEventPoller).isNotNull();
    }
}
