package com.graphql.config;

import com.graphql.entity.Author;
import com.graphql.service.AuthorService;
import graphql.scalars.ExtendedScalars;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.BatchLoaderRegistry;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Configuration
public class GraphQlConfig {

    /**
     * Register the custom Date scalar (java.time.LocalDate).
     * Uses graphql-java-extended-scalars for the coercing logic.
     */
    @Bean
    public RuntimeWiringConfigurer runtimeWiringConfigurer() {
        return wiringBuilder -> wiringBuilder.scalar(ExtendedScalars.Date);
    }

    /**
     * DataLoader for Author — solves the N+1 problem when resolving
     * Book.author for a list of books. All authorIds are collected and
     * fetched in a single batch query.
     *
     * Spring GraphQL auto-configures a BatchLoaderRegistry bean; we
     * simply register our loader into it here.
     */
    @Bean
    public Object configureBatchLoaders(BatchLoaderRegistry registry,
                                        AuthorService authorService) {
        registry.forTypePair(Long.class, Author.class)
                .withName("authorLoader")
                .registerMappedBatchLoader((authorIds, env) -> {
                    List<Author> authors = authorService.findAllByIds(List.copyOf(authorIds));
                    Map<Long, Author> authorMap = authors.stream()
                            .collect(Collectors.toMap(Author::getId, a -> a));
                    return Mono.just(authorMap);
                });
        return "batchLoaderConfigured";  // dummy return to satisfy @Bean
    }
}

