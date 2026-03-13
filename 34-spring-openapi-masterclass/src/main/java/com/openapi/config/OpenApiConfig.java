package com.openapi.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Central OpenAPI / Swagger configuration.
 *
 * Demonstrates:
 *  - Custom Info object (title, version, contact, license)
 *  - Security scheme definitions (Bearer JWT + API key)
 *  - Multiple GroupedOpenApi beans → separate Swagger UI groups
 *  - Server list (local dev + staging)
 */
@Configuration
public class OpenApiConfig {

    // ── Master OpenAPI bean ──────────────────────────────────────────────

    @Bean
    public OpenAPI masterOpenApi() {
        return new OpenAPI()
                .info(apiInfo())
                .servers(List.of(
                        new Server().url("http://localhost:8106").description("Local development"),
                        new Server().url("https://staging.example.com").description("Staging")
                ))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", bearerJwtScheme())
                        .addSecuritySchemes("apiKeyAuth", apiKeyScheme())
                )
                .externalDocs(new ExternalDocumentation()
                        .description("Spring OpenAPI Masterclass Wiki")
                        .url("https://github.com/example/spring-openapi-masterclass/wiki"));
    }

    // ── Grouped API docs ─────────────────────────────────────────────────

    /** Public v1 API group — products & orders */
    @Bean
    public GroupedOpenApi publicV1Api() {
        return GroupedOpenApi.builder()
                .group("v1-public")
                .displayName("Public API v1")
                .pathsToMatch("/api/v1/**")
                .build();
    }

    /** Admin API group — management endpoints */
    @Bean
    public GroupedOpenApi adminApi() {
        return GroupedOpenApi.builder()
                .group("admin")
                .displayName("Admin API")
                .pathsToMatch("/api/admin/**")
                .build();
    }

    /** All endpoints group */
    @Bean
    public GroupedOpenApi allApi() {
        return GroupedOpenApi.builder()
                .group("all")
                .displayName("All Endpoints")
                .pathsToMatch("/api/**")
                .build();
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private Info apiInfo() {
        return new Info()
                .title("Spring OpenAPI Masterclass")
                .version("1.0.0")
                .description("""
                        Comprehensive demonstration of OpenAPI 3.1 documentation with springdoc-openapi.
                        
                        Features covered:
                        - `@Operation`, `@ApiResponse`, `@Parameter` annotations
                        - `@Schema` for request/response model documentation
                        - `@Tag` for endpoint grouping
                        - `@SecurityScheme` — Bearer JWT and API key authentication
                        - Multiple `GroupedOpenApi` beans for versioned docs
                        - Custom `OpenApiCustomizer` for global enrichment
                        """)
                .contact(new Contact()
                        .name("API Team")
                        .email("api@example.com")
                        .url("https://example.com"))
                .license(new License()
                        .name("Apache 2.0")
                        .url("https://www.apache.org/licenses/LICENSE-2.0"));
    }

    private SecurityScheme bearerJwtScheme() {
        return new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("Provide a valid JWT token. Example: `Bearer eyJhbGci...`");
    }

    private SecurityScheme apiKeyScheme() {
        return new SecurityScheme()
                .type(SecurityScheme.Type.APIKEY)
                .in(SecurityScheme.In.HEADER)
                .name("X-API-Key")
                .description("Provide a valid API key in the X-API-Key header.");
    }
}
