package com.openapi.config;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;

/**
 * Demonstrates springdoc customizer hooks:
 *
 * <ul>
 *   <li>{@link GlobalOpenApiCustomizer} — runs once, modifies the whole spec</li>
 *   <li>{@link OperationCustomizer}     — runs per-operation, adds cross-cutting metadata</li>
 * </ul>
 */
@Configuration
public class OpenApiCustomizerConfig {

    /**
     * Adds a global 429 (Too Many Requests) response to every operation,
     * and an X-Request-ID header parameter — demonstrating spec-wide enrichment.
     */
    @Bean
    public OperationCustomizer globalOperationCustomizer() {
        return (Operation operation, HandlerMethod handlerMethod) -> {

            // Inject X-Correlation-ID header on every operation
            operation.addParametersItem(
                    new HeaderParameter()
                            .name("X-Correlation-ID")
                            .description("Optional correlation ID for distributed tracing")
                            .required(false)
                            .schema(new StringSchema())
            );

            // Add 429 response if not already declared
            if (operation.getResponses() != null
                    && !operation.getResponses().containsKey("429")) {
                operation.getResponses().addApiResponse("429",
                        new ApiResponse().description("Too many requests — rate limit exceeded"));
            }

            // Add 500 response if not already declared
            if (operation.getResponses() != null
                    && !operation.getResponses().containsKey("500")) {
                operation.getResponses().addApiResponse("500",
                        new ApiResponse().description("Internal server error"));
            }

            return operation;
        };
    }
}
