package com.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import static com.github.tomakehurst.wiremock.client.WireMock.*;

/**
 * GlobalFilterTest — verifies CorrelationIdFilter and LoggingGlobalFilter.
 *
 * - CorrelationIdFilter: X-Correlation-ID is propagated / generated
 * - LoggingGlobalFilter: does not interfere with normal routing
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.autoconfigure.exclude=" +
                "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration," +
                "org.springframework.boot.autoconfigure.data.redis.RedisReactiveAutoConfiguration," +
                "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration",
        "gateway.jwt.secret=test-secret-key-that-is-at-least-32-characters-long!",
        // Route everything via /public/** → WireMock (public = no JWT)
        "spring.cloud.gateway.routes[0].id=public-test",
        "spring.cloud.gateway.routes[0].uri=http://localhost:${test.wiremock.port}",
        "spring.cloud.gateway.routes[0].predicates[0]=Path=/public/**",
        "spring.cloud.gateway.routes[0].filters[0]=StripPrefix=0"
})
class GlobalFilterTest {

    @Autowired
    WebTestClient webTestClient;

    static WireMockServer wireMock;

    @BeforeAll
    static void startWireMock() {
        wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMock.start();
        System.setProperty("test.wiremock.port", String.valueOf(wireMock.port()));

        wireMock.stubFor(get(urlPathMatching("/public/.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"ok\":true}")));
    }

    @AfterAll
    static void stopWireMock() {
        wireMock.stop();
        System.clearProperty("test.wiremock.port");
    }

    @Test
    void correlationId_existingHeader_isPreserved() {
        webTestClient.get()
                .uri("/public/ping")
                .header("X-Correlation-ID", "my-corr-id-12345")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueMatches("X-Correlation-ID", "my-corr-id-12345");
    }

    @Test
    void correlationId_missingHeader_isGenerated() {
        webTestClient.get()
                .uri("/public/ping")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists("X-Correlation-ID");
    }

    @Test
    void correlationId_isEchoedInResponse() {
        String corrId = "echo-test-" + System.currentTimeMillis();

        webTestClient.get()
                .uri("/public/ping")
                .header("X-Correlation-ID", corrId)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Correlation-ID", corrId);
    }

    @Test
    void responseTransformation_addsGatewayVersionHeader() {
        String token = JwtTestHelper.generateToken("u1", "ROLE_USER");
        webTestClient.get()
                .uri("/public/health")
                .header("X-Correlation-ID", "filter-test")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists("X-Gateway-Version");
    }

    @Test
    void logging_doesNotBreakNormalRouting() {
        webTestClient.get()
                .uri("/public/anything")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("{\"ok\":true}");
    }
}
