package com.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * GatewayRoutesConfig — programmatic route definitions using the fluent
 * RouteLocatorBuilder DSL.
 *
 * These routes complement (or override) the YAML-based routes in application.yml.
 * Demonstrates:
 *   - StripPrefix
 *   - AddRequestHeader
 *   - RewritePath
 *   - RedirectTo
 *   - Path predicates
 *   - Header predicates
 */
@Configuration
public class GatewayRoutesConfig {

    /**
     * Programmatic routes defined in Java (alternative / supplement to YAML routes).
     *
     * Routes:
     *   1. /api/v2/users/** → user-service (rewrites path, adds internal header)
     *   2. /redirect/old-api → HTTP 301 redirect to /api/v1/
     *   3. /api/admin/**     → admin-service (header predicate: X-Admin=true)
     */
    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()

                // Route 1: API v2 user routes — strip /api/v2 prefix, add internal service header
                .route("user-service-v2", r -> r
                        .path("/api/v2/users/**")
                        .filters(f -> f
                                .stripPrefix(2)
                                .addRequestHeader("X-Service-Version", "v2")
                                .addRequestHeader("X-Internal-Token", "gateway-internal")
                                .addResponseHeader("X-Powered-By", "Spring-Cloud-Gateway")
                        )
                        .uri("lb://user-service"))

                // Route 2: Legacy redirect — 301 permanent redirect
                .route("legacy-redirect", r -> r
                        .path("/redirect/old-api/**")
                        .filters(f -> f
                                .redirect(301, "/api/v1/")
                        )
                        .uri("no://op"))

                // Route 3: Admin routes — only pass through if X-Admin header is present
                .route("admin-service", r -> r
                        .path("/api/admin/**")
                        .and()
                        .header("X-Admin", "true")
                        .filters(f -> f
                                .stripPrefix(2)
                                .addRequestHeader("X-Internal-Source", "gateway-admin")
                        )
                        .uri("lb://admin-service"))

                .build();
    }
}
