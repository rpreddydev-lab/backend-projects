package com.batchmaster.processor;

import com.batchmaster.domain.Customer;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Calculates and sets Customer tier based on totalPurchases.
 * Demonstrates: enrichment processor that derives a value from existing fields.
 *
 * Tier thresholds:
 *   < 1,000  → BRONZE
 *   < 5,000  → SILVER
 *   < 20,000 → GOLD
 *   >= 20,000→ PLATINUM
 */
@Component
public class CustomerTierEnrichmentProcessor implements ItemProcessor<Customer, Customer> {

    private static final BigDecimal SILVER_THRESHOLD   = BigDecimal.valueOf(1_000);
    private static final BigDecimal GOLD_THRESHOLD     = BigDecimal.valueOf(5_000);
    private static final BigDecimal PLATINUM_THRESHOLD = BigDecimal.valueOf(20_000);

    @Override
    public Customer process(Customer customer) {
        // Skip inactive customers (filter = null)
        if ("INACTIVE".equalsIgnoreCase(customer.getStatus())) {
            return null;
        }

        BigDecimal purchases = customer.getTotalPurchases();
        if (purchases == null) {
            purchases = BigDecimal.ZERO;
            customer.setTotalPurchases(purchases);
        }

        String tier;
        if (purchases.compareTo(SILVER_THRESHOLD) < 0) {
            tier = "BRONZE";
        } else if (purchases.compareTo(GOLD_THRESHOLD) < 0) {
            tier = "SILVER";
        } else if (purchases.compareTo(PLATINUM_THRESHOLD) < 0) {
            tier = "GOLD";
        } else {
            tier = "PLATINUM";
        }

        customer.setTier(tier);

        // Default status
        if (customer.getStatus() == null || customer.getStatus().isBlank()) {
            customer.setStatus("ACTIVE");
        }

        return customer;
    }
}
