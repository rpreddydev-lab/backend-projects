package com.docker.masterclass.health;

import com.docker.masterclass.repository.ProductRepository;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Custom Database Health Indicator – reports active product count.
 * Contributes to /actuator/health used by Docker HEALTHCHECK.
 */
@Component("database-products")
public class DatabaseHealthIndicator implements HealthIndicator {

    private final ProductRepository productRepository;

    public DatabaseHealthIndicator(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public Health health() {
        try {
            long count = productRepository.countByActiveTrue();
            return Health.up()
                    .withDetail("activeProducts", count)
                    .withDetail("info", "PostgreSQL reachable via Docker network")
                    .build();
        } catch (Exception e) {
            return Health.down()
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }
}
