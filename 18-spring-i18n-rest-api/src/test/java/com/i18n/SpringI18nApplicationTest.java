package com.i18n;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/**
 * Smoke test – verifies the application context loads successfully.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SpringI18nApplicationTest {

    @Test
    void contextLoads() {
        // If the Spring context starts without an exception, the test passes.
    }
}
