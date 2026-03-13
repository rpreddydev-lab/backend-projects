package com.security.keycloak.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.reactive.function.client.ServletOAuth2AuthorizedClientExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * WebClientConfig — Concept: Service-to-Service (Machine-to-Machine) OAuth2
 *
 * When a backend service needs to call ANOTHER protected backend service,
 * it cannot use a user's token (the user may not be present). Instead it uses
 * the OAuth2 CLIENT CREDENTIALS flow:
 *
 *   Service A (this app)  →  Keycloak  →  access_token (service account)
 *   Service A  →  calls Service B  →  sends access_token in Authorization header
 *
 * Spring Security's OAuth2 Client automatically:
 *   1. Fetches a client_credentials token from Keycloak on first request
 *   2. Caches the token for its lifetime (avoids re-fetching on every call)
 *   3. Refreshes automatically when the token expires
 *
 * Configuration in application.properties:
 *   spring.security.oauth2.client.registration.keycloak-service.client-id=...
 *   spring.security.oauth2.client.registration.keycloak-service.client-secret=...
 *   spring.security.oauth2.client.registration.keycloak-service.authorization-grant-type=client_credentials
 *   spring.security.oauth2.client.provider.keycloak-service.token-uri=...
 *
 * Usage in service layer:
 *   @Autowired WebClient keycloakWebClient;
 *
 *   keycloakWebClient.get()
 *       .uri("http://other-service/api/resource")
 *       .attributes(clientRegistrationId("keycloak-service")) // picks which registration
 *       .retrieve()
 *       .bodyToMono(Resource.class)
 *       .block();
 *
 * The clientRegistrationId attribute tells the filter which client registration
 * (and thus which OAuth2 server + credentials) to use for this request.
 */
@Configuration
public class WebClientConfig {

    private static final Logger log = LoggerFactory.getLogger(WebClientConfig.class);

    @Value("${app.webclient.base-url:http://localhost:8090}")
    private String baseUrl;

    /**
     * OAuth2AuthorizedClientManager for non-servlet contexts (background threads,
     * scheduled tasks, reactive pipelines).
     *
     * The regular WebSessionOAuth2AuthorizedClientRepository is tied to the HTTP
     * session. AuthorizedClientServiceOAuth2AuthorizedClientManager stores tokens
     * in an in-memory service, suitable for client_credentials flow.
     */
    @Bean
    public OAuth2AuthorizedClientManager authorizedClientManager(
            ClientRegistrationRepository clientRegistrationRepository,
            OAuth2AuthorizedClientService authorizedClientService) {

        var provider = OAuth2AuthorizedClientProviderBuilder.builder()
                .clientCredentials()        // grant_type=client_credentials
                .refreshToken()             // refresh if refresh_token available
                .build();

        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(
                clientRegistrationRepository,
                authorizedClientService);
        manager.setAuthorizedClientProvider(provider);

        log.debug("[WEB_CLIENT] OAuth2AuthorizedClientManager configured");
        return manager;
    }

    /**
     * WebClient pre-configured with OAuth2 filter.
     *
     * The ServletOAuth2AuthorizedClientExchangeFilterFunction intercepts each
     * outgoing request and injects a valid Bearer token into the Authorization header.
     * Token acquisition and caching is fully automatic.
     */
    @Bean
    public WebClient keycloakWebClient(OAuth2AuthorizedClientManager authorizedClientManager) {
        var oauth2Filter = new ServletOAuth2AuthorizedClientExchangeFilterFunction(authorizedClientManager);
        // Set the default client registration to use when no explicit clientRegistrationId attribute
        oauth2Filter.setDefaultClientRegistrationId("keycloak-service");

        return WebClient.builder()
                .baseUrl(baseUrl)
                .filter(oauth2Filter)
                .build();
    }
}
