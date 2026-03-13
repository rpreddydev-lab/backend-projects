package com.testing.client;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.maciejwalkowiak.wiremock.spring.ConfigureWireMock;
import com.maciejwalkowiak.wiremock.spring.EnableWireMock;
import com.maciejwalkowiak.wiremock.spring.InjectWireMock;
import com.testing.client.WeatherClient.WeatherResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Demonstrates WireMock (wiremock-spring-boot 3.x) to stub external HTTP dependencies.
 *
 * Key concepts:
 * - @EnableWireMock / @ConfigureWireMock: auto-starts WireMock server on a random port
 * - @InjectWireMock: inject the WireMock instance to register stubs programmatically
 * - @DynamicPropertySource: point weather.api.base-url at the WireMock server URL
 * - stubFor(get(...).willReturn(...)): define HTTP stubs
 * - verify(getRequestedFor(...)): assert the HTTP request was made with expected parameters
 *
 * Benefits:
 * - Tests run without real external service — deterministic, fast, offline
 * - Can simulate errors, timeouts, slow responses
 * - Verifies exact HTTP interactions (headers, query params, body)
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnableWireMock({
        @ConfigureWireMock(name = "weather-service", property = "weather.api.base-url")
})
@DisplayName("WeatherClient WireMock Tests")
class WeatherClientWireMockTest {

    @InjectWireMock("weather-service")
    private com.github.tomakehurst.wiremock.WireMockServer wireMock;

    @Autowired
    private WeatherClient weatherClient;

    // -----------------------------------------------------------------------
    // Successful responses
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("Successful stubs")
    class SuccessStubs {

        @Test
        @DisplayName("getWeather returns deserialized WeatherResponse for London")
        void getWeather_london_returnsResponse() {
            // Arrange — register a stub for GET /v1/weather?city=London
            wireMock.stubFor(get(urlPathEqualTo("/v1/weather"))
                    .withQueryParam("city", equalTo("London"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/json")
                            .withBody("""
                                    {
                                      "city": "London",
                                      "temperatureCelsius": 15.5,
                                      "condition": "Cloudy"
                                    }
                                    """)));

            // Act
            WeatherResponse response = weatherClient.getWeather("London");

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.city()).isEqualTo("London");
            assertThat(response.temperatureCelsius()).isEqualTo(15.5);
            assertThat(response.condition()).isEqualTo("Cloudy");
        }

        @Test
        @DisplayName("getWeather returns response for Tokyo")
        void getWeather_tokyo_returnsResponse() {
            wireMock.stubFor(get(urlPathEqualTo("/v1/weather"))
                    .withQueryParam("city", equalTo("Tokyo"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/json")
                            .withBody("""
                                    {
                                      "city": "Tokyo",
                                      "temperatureCelsius": 22.0,
                                      "condition": "Sunny"
                                    }
                                    """)));

            WeatherResponse response = weatherClient.getWeather("Tokyo");

            assertThat(response.city()).isEqualTo("Tokyo");
            assertThat(response.temperatureCelsius()).isEqualTo(22.0);
            assertThat(response.condition()).isEqualTo("Sunny");
        }

        @Test
        @DisplayName("WireMock verifies exact HTTP request was made with correct query param")
        void getWeather_verifiesHttpInteraction() {
            wireMock.stubFor(get(urlPathEqualTo("/v1/weather"))
                    .withQueryParam("city", equalTo("Paris"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/json")
                            .withBody("""
                                    {
                                      "city": "Paris",
                                      "temperatureCelsius": 18.0,
                                      "condition": "Partly Cloudy"
                                    }
                                    """)));

            weatherClient.getWeather("Paris");

            // Verify the HTTP call was made exactly once with the right query param
            wireMock.verify(1, getRequestedFor(urlPathEqualTo("/v1/weather"))
                    .withQueryParam("city", equalTo("Paris")));
        }
    }

    // -----------------------------------------------------------------------
    // Error / fault stubs
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("Error stubs")
    class ErrorStubs {

        @Test
        @DisplayName("500 Internal Server Error causes exception")
        void getWeather_500_throwsException() {
            wireMock.stubFor(get(urlPathEqualTo("/v1/weather"))
                    .withQueryParam("city", equalTo("ErrorCity"))
                    .willReturn(aResponse()
                            .withStatus(500)
                            .withBody("Internal Server Error")));

            // RestClient throws HttpServerErrorException (5xx)
            assertThatThrownBy(() -> weatherClient.getWeather("ErrorCity"))
                    .isInstanceOf(Exception.class);
        }

        @Test
        @DisplayName("404 Not Found causes exception")
        void getWeather_404_throwsException() {
            wireMock.stubFor(get(urlPathEqualTo("/v1/weather"))
                    .withQueryParam("city", equalTo("UnknownCity"))
                    .willReturn(aResponse()
                            .withStatus(404)
                            .withBody("City not found")));

            assertThatThrownBy(() -> weatherClient.getWeather("UnknownCity"))
                    .isInstanceOf(Exception.class);
        }

        @Test
        @DisplayName("Simulated network delay — stub with fixed delay")
        void getWeather_withDelay_returnsResponseSlowly() {
            wireMock.stubFor(get(urlPathEqualTo("/v1/weather"))
                    .withQueryParam("city", equalTo("SlowCity"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/json")
                            .withFixedDelay(200)          // 200ms artificial delay
                            .withBody("""
                                    {
                                      "city": "SlowCity",
                                      "temperatureCelsius": 10.0,
                                      "condition": "Foggy"
                                    }
                                    """)));

            long start = System.currentTimeMillis();
            WeatherResponse response = weatherClient.getWeather("SlowCity");
            long elapsed = System.currentTimeMillis() - start;

            assertThat(response.city()).isEqualTo("SlowCity");
            assertThat(elapsed).isGreaterThanOrEqualTo(200L);
        }
    }
}
