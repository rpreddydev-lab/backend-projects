package com.saga.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic orderCreatedTopic() {
        return TopicBuilder.name("order-created").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic paymentResultTopic() {
        return TopicBuilder.name("payment-result").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic inventoryResultTopic() {
        return TopicBuilder.name("inventory-result").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic shippingResultTopic() {
        return TopicBuilder.name("shipping-result").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic orderCancelledTopic() {
        return TopicBuilder.name("order-cancelled").partitions(3).replicas(1).build();
    }
}
