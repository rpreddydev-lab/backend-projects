package com.eventsourcing;

import com.eventsourcing.domain.AccountEventRepository;
import com.eventsourcing.domain.AccountProjectionRepository;
import com.eventsourcing.service.AccountService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class SpringEventSourcingApplicationTests {

    @Autowired AccountService accountService;
    @Autowired AccountEventRepository eventRepository;
    @Autowired AccountProjectionRepository projectionRepository;

    @Test
    @DisplayName("Application context loads — AccountService, event store, and projection repo are wired")
    void contextLoads() {
        assertThat(accountService).isNotNull();
        assertThat(eventRepository).isNotNull();
        assertThat(projectionRepository).isNotNull();
    }
}
