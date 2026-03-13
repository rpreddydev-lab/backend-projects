package com.batchmaster.writer;

import com.batchmaster.domain.Customer;
import com.batchmaster.domain.Product;
import com.batchmaster.domain.Transaction;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.batch.item.database.JpaItemWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * JpaItemWriter beans for Product, Customer, and Transaction.
 * Demonstrates: JPA-based writing using merge semantics (upsert-like).
 */
@Configuration
public class JpaItemWriterConfig {

    /**
     * Persists Product entities via JPA EntityManager.merge().
     * If the entity already exists (same ID) it is updated; otherwise inserted.
     */
    @Bean
    public JpaItemWriter<Product> productJpaItemWriter(EntityManagerFactory emf) {
        JpaItemWriter<Product> writer = new JpaItemWriter<>();
        writer.setEntityManagerFactory(emf);
        return writer;
    }

    /**
     * Persists Customer entities via JPA.
     */
    @Bean
    public JpaItemWriter<Customer> customerJpaItemWriter(EntityManagerFactory emf) {
        JpaItemWriter<Customer> writer = new JpaItemWriter<>();
        writer.setEntityManagerFactory(emf);
        return writer;
    }

    /**
     * Persists Transaction entities via JPA.
     */
    @Bean
    public JpaItemWriter<Transaction> transactionJpaItemWriter(EntityManagerFactory emf) {
        JpaItemWriter<Transaction> writer = new JpaItemWriter<>();
        writer.setEntityManagerFactory(emf);
        return writer;
    }
}
