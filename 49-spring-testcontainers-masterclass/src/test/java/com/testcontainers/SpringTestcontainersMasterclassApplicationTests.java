package com.testcontainers;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Context loads test — verifies the Spring context starts correctly
 * against a real PostgreSQL container provided by Testcontainers.
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class SpringTestcontainersMasterclassApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("testcontainers_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    com.testcontainers.service.ProductService productService;

    @Autowired
    com.testcontainers.domain.ProductRepository productRepository;

    @Test
    @DisplayName("Application context loads with real PostgreSQL container")
    void contextLoads() {
        assertThat(productService).isNotNull();
        assertThat(productRepository).isNotNull();
        assertThat(postgres.isRunning()).isTrue();
    }
}
