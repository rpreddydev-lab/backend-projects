package com.batchmaster.reader;

import com.batchmaster.domain.Customer;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.mapping.BeanWrapperFieldSetMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

/**
 * FlatFileItemReader for customers.csv.
 * Demonstrates date conversion via custom FieldSetMapper.
 */
@Configuration
public class CustomerItemReaderConfig {

    @Bean
    public FlatFileItemReader<Customer> customerCsvItemReader() {
        BeanWrapperFieldSetMapper<Customer> fieldSetMapper = new BeanWrapperFieldSetMapper<>();
        fieldSetMapper.setTargetType(Customer.class);

        return new FlatFileItemReaderBuilder<Customer>()
                .name("customerCsvItemReader")
                .resource(new ClassPathResource("input/customers.csv"))
                .linesToSkip(1)
                .delimited()
                .delimiter(",")
                .names("firstName", "lastName", "email", "phone",
                        "addressLine1", "city", "state", "postalCode", "country",
                        "dateOfBirth", "totalPurchases", "tier", "status")
                .fieldSetMapper(new CustomerFieldSetMapper())
                .build();
    }
}
