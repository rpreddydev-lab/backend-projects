package com.batchmaster.reader;

import com.batchmaster.domain.StagingTransaction;
import com.batchmaster.domain.Customer;
import org.springframework.batch.item.database.JdbcPagingItemReader;
import org.springframework.batch.item.database.JpaPagingItemReader;
import org.springframework.batch.item.database.Order;
import org.springframework.batch.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.item.database.builder.JpaPagingItemReaderBuilder;
import org.springframework.batch.item.database.support.H2PagingQueryProvider;
import org.springframework.batch.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.DataClassRowMapper;

import javax.sql.DataSource;
import jakarta.persistence.EntityManagerFactory;
import java.util.HashMap;
import java.util.Map;

/**
 * Demonstrates database-sourced readers:
 * <ul>
 *   <li>{@link JdbcPagingItemReader} — reads staging_transactions directly via JDBC</li>
 *   <li>{@link JpaPagingItemReader}  — reads customers via JPA/JPQL</li>
 * </ul>
 */
@Configuration
public class DatabaseItemReaderConfig {

    /**
     * JdbcPagingItemReader — reads unprocessed rows from staging_transactions.
     * Demonstrates: SqlPagingQueryProviderFactoryBean, RowMapper, sort key required for paging.
     */
    @Bean
    public JdbcPagingItemReader<StagingTransaction> stagingTransactionJdbcReader(DataSource dataSource) throws Exception {
        SqlPagingQueryProviderFactoryBean queryProvider = new SqlPagingQueryProviderFactoryBean();
        queryProvider.setDataSource(dataSource);
        queryProvider.setSelectClause("""
                SELECT id, reference_number, customer_email, product_sku,
                       amount, currency, status, payment_method,
                       transaction_date, channel, processed, error_message, imported_at
                """);
        queryProvider.setFromClause("FROM staging_transactions");
        queryProvider.setWhereClause("WHERE processed = false");

        Map<String, Order> sortKeys = new HashMap<>();
        sortKeys.put("id", Order.ASCENDING);
        queryProvider.setSortKeys(sortKeys);

        return new JdbcPagingItemReaderBuilder<StagingTransaction>()
                .name("stagingTransactionJdbcReader")
                .dataSource(dataSource)
                .queryProvider(queryProvider.getObject())
                .pageSize(100)
                .rowMapper(new StagingTransactionRowMapper())
                .build();
    }

    /**
     * JpaPagingItemReader — reads Customer entities via JPQL.
     * Demonstrates: JPQL named query, page size, EntityManagerFactory.
     */
    @Bean
    public JpaPagingItemReader<Customer> customerJpaPagingItemReader(EntityManagerFactory entityManagerFactory) {
        return new JpaPagingItemReaderBuilder<Customer>()
                .name("customerJpaPagingItemReader")
                .entityManagerFactory(entityManagerFactory)
                .queryString("SELECT c FROM Customer c WHERE c.status = 'ACTIVE' ORDER BY c.id ASC")
                .pageSize(50)
                .build();
    }
}
