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
 * GatewayRoutingTest — verifies that YAML and programmatic routes correctly
 * forward requests to the appropriate backend with the expected filters applied.
 *
 * Uses WireMock as the fake downstream service.
 * Verifies:
 *   - Requests are forwarded to the correct path (StripPrefix)
 *   - Request headers are added (AddRequestHeader, RequestTransformation)
 *   - Response headers are present (ResponseTransformation)
 *   - RewritePath works correctly
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.autoconfigure.exclude=" +
                "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration," +
                "org.springframework.boot.autoconfigure.data.redis.RedisReactiveAutoConfiguration," +
                "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration",
        "gateway.jwt.secret=test-secret-key-that-is-at-least-32-characters-long!",
        // Override URI to point to WireMock instead of lb://
        "spring.cloud.gateway.routes[0].id=user-route-test",
        "spring.cloud.gateway.routes[0].uri=http://localhost:${test.wiremock.port}",
        "spring.cloud.gateway.routes[0].predicates[0]=Path=/api/v1/users/**",
        "spring.cloud.gateway.routes[0].filters[0]=StripPrefix=2",
        "spring.cloud.gateway.routes[0].filters[1]=AddRequestHeader=X-Internal-Source, gateway",
        "spring.cloud.gateway.routes[0].filters[2]=RequestTransformation=X-Service-Id, user-service",
        "spring.cloud.gateway.routes[1].id=public-route-test",
        "spring.cloud.gateway.routes[1].uri=http://localhost:${test.wiremock.port}",
        "spring.cloud.gateway.routes[1].predicates[0]=Path=/public/**",
        "spring.cloud.gateway.routes[1].filters[0]=StripPrefix=0",
        "spring.cloud.gateway.routes[2].id=rewrite-route-test",
        "spring.cloud.gateway.routes[2].uri=http://localhost:${test.wiremock.port}",
        "spring.cloud.gateway.routes[2].predicates[0]=Path=/api/v1/products/**",
        "spring.cloud.gateway.routes[2].filters[0]=RewritePath=/api/v1/products/(?<segment>.*), /products/${segment}"
})
class GatewayRoutingTest {

    @Autowired
    WebTestClient webTestClient;

    static WireMockServer wireMock;

    @BeforeAll
    static void startWireMock() {
        wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMock.start();
        System.setProperty("test.wiremock.port", String.valueOf(wireMock.port()));

        // Backend stubs — verify headers forwarded
        wireMock.stubFor(get(urlPathMatching("/users.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"users\":[]}")));

        wireMock.stubFor(get(urlPathMatching("/public/.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withBody("{\"public\":true}")));

        wireMock.stubFor(get(urlPathMatching("/products/.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withBody("{\"products\":[]}")));
    }

    @AfterAll
    static void stopWireMock() {
        wireMock.stop();
        System.clearProperty("test.wiremock.port");
    }

    @Test
    void stripPrefix_userRoute_stripsApiV1() {
        String token = JwtTestHelper.generateToken("u1", "ROLE_USER");

        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("{\"users\":[]}");

        // Verify WireMock received request at /users (not /api/v1/users)
        wireMock.verify(getRequestedFor(urlPathMatching("/users.*")));
    }

    @Test
    void addRequestHeader_sentToBackend() {
        String token = JwtTestHelper.generateToken("u1", "ROLE_USER");

        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk();

        wireMock.verify(getRequestedFor(urlPathMatching("/users.*"))
                .withHeader("X-Internal-Source", equalTo("gateway")));
    }

    @Test
    void requestTransformation_headerSentToBackend() {
        String token = JwtTestHelper.generateToken("u1", "ROLE_USER");

        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk();

        wireMock.verify(getRequestedFor(urlPathMatching("/users.*"))
                .withHeader("X-Service-Id", equalTo("user-service")));
    }

    @Test
    void rewritePath_productsRoute_rewritesCorrectly() {
        String token = JwtTestHelper.generateToken("u1", "ROLE_USER");

        webTestClient.get()
                .uri("/api/v1/products/123")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk();

        wireMock.verify(getRequestedFor(urlEqualTo("/products/123")));
    }

    @Test
    void publicRoute_noAuthRequired_forwardsRequest() {
        webTestClient.get()
                .uri("/public/info")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("{\"public\":true}");
    }

    @Test
    void responseTransformation_addsServedByHeader() {
        String token = JwtTestHelper.generateToken("u1", "ROLE_USER");

        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueMatches("X-Served-By", ".*gateway.*");
    }

    @Test
    void correlationId_isForwardedToBackend() {
        webTestClient.get()
                .uri("/public/anything")
                .header("X-Correlation-ID", "route-test-corr-id")
                .exchange()
                .expectStatus().isOk();

        wireMock.verify(getRequestedFor(urlPathMatching("/public/.*"))
                .withHeader("X-Correlation-ID", equalTo("route-test-corr-id")));
    }

    @Test
    void jwtClaims_forwardedAsHeaders() {
        String token = JwtTestHelper.generateToken("user-999", "ROLE_ADMIN");

        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk();

        wireMock.verify(getRequestedFor(urlPathMatching("/users.*"))
                .withHeader("X-User-Id",   equalTo("user-999"))
                .withHeader("X-User-Role", equalTo("ROLE_ADMIN")));
    }
}
