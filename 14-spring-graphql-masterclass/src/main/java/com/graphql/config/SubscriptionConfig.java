package com.graphql.config;

import com.graphql.entity.Book;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Sinks;

@Configuration
public class SubscriptionConfig {

    /**
     * A multicast Sinks that fans out each newly created Book
     * to all active GraphQL subscription connections.
     * onBackpressureBuffer keeps events until consumers catch up.
     */
    @Bean
    public Sinks.Many<Book> bookSink() {
        return Sinks.many().multicast().onBackpressureBuffer();
    }
}
