package com.testing.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * External HTTP client — demonstrates WireMock stubbing in tests.
 */
@Component
public class WeatherClient {

    public record WeatherResponse(String city, double temperatureCelsius, String condition) {}

    private final RestClient restClient;

    public WeatherClient(@Value("${weather.api.base-url:http://api.weatherservice.com}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public WeatherResponse getWeather(String city) {
        return restClient.get()
                .uri("/v1/weather?city={city}", city)
                .retrieve()
                .body(WeatherResponse.class);
    }
}
