package com.batchmaster.processor;

import com.batchmaster.domain.Customer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerTierEnrichmentProcessorTest {

    private final CustomerTierEnrichmentProcessor processor = new CustomerTierEnrichmentProcessor();

    @ParameterizedTest(name = "purchases={0} -> tier={1}")
    @CsvSource({
        "0.00,    BRONZE",
        "999.99,  BRONZE",
        "1000.00, SILVER",
        "4999.99, SILVER",
        "5000.00, GOLD",
        "19999.99,GOLD",
        "20000.00,PLATINUM",
        "50000.00,PLATINUM"
    })
    void process_setsCorrectTier(String purchases, String expectedTier) throws Exception {
        Customer customer = activeCustomer(purchases);

        Customer result = processor.process(customer);

        assertThat(result).isNotNull();
        assertThat(result.getTier()).isEqualTo(expectedTier.trim());
    }

    @Test
    void process_inactiveCustomer_returnsNull() throws Exception {
        Customer customer = new Customer();
        customer.setStatus("INACTIVE");
        customer.setTotalPurchases(BigDecimal.valueOf(5000));

        Customer result = processor.process(customer);

        assertThat(result).isNull();
    }

    @Test
    void process_nullTotalPurchases_defaultsToZeroAndBronze() throws Exception {
        Customer customer = activeCustomer(null);
        customer.setTotalPurchases(null);

        Customer result = processor.process(customer);

        assertThat(result).isNotNull();
        assertThat(result.getTier()).isEqualTo("BRONZE");
        assertThat(result.getTotalPurchases()).isEqualTo(BigDecimal.ZERO);
    }

    @Test
    void process_nullStatus_defaultsToActive() throws Exception {
        Customer customer = activeCustomer("500.00");
        customer.setStatus(null);

        Customer result = processor.process(customer);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo("ACTIVE");
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private Customer activeCustomer(String purchases) {
        Customer c = new Customer();
        c.setFirstName("Test");
        c.setLastName("User");
        c.setEmail("test@example.com");
        c.setStatus("ACTIVE");
        if (purchases != null) {
            c.setTotalPurchases(new BigDecimal(purchases));
        }
        return c;
    }
}
