package com.batchmaster.reader;

import com.batchmaster.domain.Transaction;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.batch.item.json.JacksonJsonObjectReader;
import org.springframework.batch.item.json.JsonItemReader;
import org.springframework.batch.item.json.builder.JsonItemReaderBuilder;
import org.springframework.batch.item.xml.StaxEventItemReader;
import org.springframework.batch.item.xml.builder.StaxEventItemReaderBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;

/**
 * Demonstrates two alternative readers for Transaction data:
 * <ul>
 *   <li>{@link StaxEventItemReader} — streaming XML reader (StAX based)</li>
 *   <li>{@link JsonItemReader}      — streaming JSON array reader</li>
 * </ul>
 */
@Configuration
public class TransactionItemReaderConfig {

    /**
     * StaxEventItemReader reads transactions.xml using JAXB unmarshalling.
     * Uses StAX (Streaming API for XML) so only one record is in memory at a time.
     */
    @Bean
    public StaxEventItemReader<Transaction> transactionXmlItemReader() {
        Jaxb2Marshaller unmarshaller = new Jaxb2Marshaller();
        unmarshaller.setClassesToBeBound(Transaction.class);

        return new StaxEventItemReaderBuilder<Transaction>()
                .name("transactionXmlItemReader")
                .resource(new ClassPathResource("input/transactions.xml"))
                .addFragmentRootElements("transaction")
                .unmarshaller(unmarshaller)
                .build();
    }

    /**
     * JsonItemReader reads transactions.json using Jackson.
     * Streams the JSON array one element at a time.
     */
    @Bean
    public JsonItemReader<Transaction> transactionJsonItemReader() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        return new JsonItemReaderBuilder<Transaction>()
                .name("transactionJsonItemReader")
                .resource(new ClassPathResource("input/transactions.json"))
                .jsonObjectReader(new JacksonJsonObjectReader<>(objectMapper, Transaction.class))
                .build();
    }
}
