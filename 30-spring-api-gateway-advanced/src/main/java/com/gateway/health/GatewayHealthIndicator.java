package com.gateway.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.ReactiveHealthIndicator;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * GatewayHealthIndicator — contributes a "gateway" component to the
 * /actuator/health endpoint showing the number of registered routes.
 */
@Component("gateway-routes")
public class GatewayHealthIndicator implements ReactiveHealthIndicator {

    private final RouteLocator routeLocator;

    public GatewayHealthIndicator(RouteLocator routeLocator) {
        this.routeLocator = routeLocator;
    }

    @Override
    public Mono<Health> health() {
        return routeLocator.getRoutes()
                .count()
                .map(count -> Health.up()
                        .withDetail("registeredRoutes", count)
                        .build())
                .onErrorReturn(Health.down()
                        .withDetail("error", "Unable to fetch routes")
                        .build());
    }
}
