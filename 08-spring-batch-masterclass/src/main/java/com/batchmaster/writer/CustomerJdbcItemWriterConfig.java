package com.batchmaster.writer;

import com.batchmaster.domain.Customer;
import org.springframework.batch.item.database.JdbcBatchItemWriter;
import org.springframework.batch.item.database.builder.JdbcBatchItemWriterBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * JdbcBatchItemWriter for Customer.
 * Demonstrates: named-parameter SQL upsert using JDBC batch inserts.
 *
 * H2 syntax: MERGE INTO ... is used for upsert.
 * In production (PostgreSQL), use INSERT ... ON CONFLICT DO UPDATE.
 */
@Configuration
public class CustomerJdbcItemWriterConfig {

    private static final String H2_UPSERT_SQL = """
            MERGE INTO customers (
                first_name, last_name, email, phone,
                address_line1, city, state, postal_code, country,
                date_of_birth, total_purchases, tier, status,
                created_at, updated_at
            ) KEY (email) VALUES (
                :firstName, :lastName, :email, :phone,
                :addressLine1, :city, :state, :postalCode, :country,
                :dateOfBirth, :totalPurchases, :tier, :status,
                CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
            )
            """;

    /**
     * Uses BeanPropertyItemSqlParameterSourceProvider so Spring automatically
     * maps bean properties to named SQL parameters.
     */
    @Bean
    public JdbcBatchItemWriter<Customer> customerJdbcItemWriter(DataSource dataSource) {
        return new JdbcBatchItemWriterBuilder<Customer>()
                .dataSource(dataSource)
                .sql(H2_UPSERT_SQL)
                .beanMapped()      // maps Customer getters to :firstName, :email, etc.
                .build();
    }
}
