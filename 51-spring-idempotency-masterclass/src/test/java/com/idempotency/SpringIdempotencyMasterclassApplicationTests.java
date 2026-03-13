package com.idempotency;

import com.idempotency.domain.IdempotencyRecordRepository;
import com.idempotency.service.PaymentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class SpringIdempotencyMasterclassApplicationTests {

    @Autowired PaymentService paymentService;
    @Autowired IdempotencyRecordRepository idempotencyRepo;

    @Test
    @DisplayName("Application context loads — PaymentService and IdempotencyRecordRepository are wired")
    void contextLoads() {
        assertThat(paymentService).isNotNull();
        assertThat(idempotencyRepo).isNotNull();
    }
}
