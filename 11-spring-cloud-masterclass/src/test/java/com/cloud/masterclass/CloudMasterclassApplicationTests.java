package com.cloud.masterclass;

import com.cloud.masterclass.config.TestAwsConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spring Boot context load test.
 *
 * <p>Verifies all Spring beans wire together correctly in the test profile.
 * Kafka and Redis autoconfiguration are excluded because no broker/server
 * is available during this lightweight smoke test — they are exercised
 * in the dedicated integration tests.
 */
@SpringBootTest
@ImportAutoConfiguration(exclude = {
        KafkaAutoConfiguration.class,
        RedisAutoConfiguration.class
})
@ActiveProfiles("test")
@Import(TestAwsConfig.class)
class CloudMasterclassApplicationTests {

    @Test
    void contextLoads() {
        // If this passes, all Spring beans wired correctly
    }
}
