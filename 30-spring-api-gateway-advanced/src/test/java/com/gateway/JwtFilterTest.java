package com.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import static com.github.tomakehurst.wiremock.client.WireMock.*;

/**
 * JwtFilterTest — verifies JWT authentication filter behaviour.
 *
 * Routes used: /test/** → WireMock (public excluded from JWT).
 * Protected routes: /api/v1/users/** → requires valid JWT.
 * Public routes: /auth/**, /public/**, /fallback/**
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.autoconfigure.exclude=" +
                "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration," +
                "org.springframework.boot.autoconfigure.data.redis.RedisReactiveAutoConfiguration," +
                "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration",
        "gateway.jwt.secret=test-secret-key-that-is-at-least-32-characters-long!",
        "spring.cloud.gateway.routes[0].id=user-service-test",
        "spring.cloud.gateway.routes[0].uri=http://localhost:${test.wiremock.port}",
        "spring.cloud.gateway.routes[0].predicates[0]=Path=/api/v1/users/**",
        "spring.cloud.gateway.routes[0].filters[0]=StripPrefix=2",
        "spring.cloud.gateway.routes[1].id=auth-service-test",
        "spring.cloud.gateway.routes[1].uri=http://localhost:${test.wiremock.port}",
        "spring.cloud.gateway.routes[1].predicates[0]=Path=/auth/**",
        "spring.cloud.gateway.routes[1].filters[0]=StripPrefix=0",
        "spring.cloud.gateway.routes[2].id=public-service-test",
        "spring.cloud.gateway.routes[2].uri=http://localhost:${test.wiremock.port}",
        "spring.cloud.gateway.routes[2].predicates[0]=Path=/public/**",
        "spring.cloud.gateway.routes[2].filters[0]=StripPrefix=0"
})
class JwtFilterTest {

    @Autowired
    WebTestClient webTestClient;

    static WireMockServer wireMock;
    static int wireMockPort;

    @BeforeAll
    static void startWireMock() {
        wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMock.start();
        wireMockPort = wireMock.port();
        System.setProperty("test.wiremock.port", String.valueOf(wireMockPort));

        // stub: /users → 200
        wireMock.stubFor(get(urlPathMatching("/users.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"users\":[]}")));

        // stub: /auth/login → 200
        wireMock.stubFor(post(urlPathMatching("/auth/.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withBody("{\"token\":\"dummy\"}")));

        // stub: /public/ → 200
        wireMock.stubFor(get(urlPathMatching("/public/.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withBody("{\"public\":true}")));
    }

    @AfterAll
    static void stopWireMock() {
        wireMock.stop();
        System.clearProperty("test.wiremock.port");
    }

    // ─── Protected endpoint ───────────────────────────────────────────────────

    @Test
    void protectedEndpoint_withValidJwt_returns200() {
        String token = JwtTestHelper.generateToken("user-123", "ROLE_USER");

        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void protectedEndpoint_withoutJwt_returns401() {
        webTestClient.get()
                .uri("/api/v1/users")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void protectedEndpoint_withExpiredJwt_returns401() {
        String token = JwtTestHelper.generateExpiredToken("user-expired");

        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void protectedEndpoint_withWrongSignature_returns401() {
        String token = JwtTestHelper.generateTokenWithWrongSecret("user-wrong");

        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void protectedEndpoint_withMalformedToken_returns401() {
        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer this-is-not-a-jwt")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void protectedEndpoint_withNoBearerPrefix_returns401() {
        String token = JwtTestHelper.generateToken("user-123", "ROLE_USER");

        webTestClient.get()
                .uri("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, token)   // missing "Bearer "
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ─── Public endpoints (no JWT required) ──────────────────────────────────

    @Test
    void authEndpoint_isPublic_noJwtRequired() {
        webTestClient.post()
                .uri("/auth/login")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void publicEndpoint_isPublic_noJwtRequired() {
        webTestClient.get()
                .uri("/public/info")
                .exchange()
                .expectStatus().isOk();
    }
}
