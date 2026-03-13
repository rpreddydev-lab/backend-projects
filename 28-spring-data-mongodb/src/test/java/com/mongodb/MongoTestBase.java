package com.mongodb;

import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * MongoTestBase — shared Testcontainers base class for all MongoDB slice tests.
 *
 * Uses {@link DataMongoTest} which:
 *  - Loads ONLY MongoDB-related beans (repositories, MongoTemplate, converters)
 *  - Does NOT load @Service, @Controller, @Component beans
 *  - Significantly faster than @SpringBootTest
 *
 * The @Container starts a real MongoDB instance in Docker. Spring Boot's
 * DynamicPropertySource wires the container's connection URI into the
 * application context BEFORE the context is initialised — so every test
 * class that extends this base gets an isolated, fresh MongoDB instance.
 *
 * @AfterEach drops all collections so tests are isolated from each other.
 */
@DataMongoTest
@Testcontainers
@Import({com.mongodb.config.MongoConverterConfig.class, com.mongodb.SpringDataMongoApplication.class})
public abstract class MongoTestBase {

    @Container
    static MongoDBContainer mongoDBContainer = new MongoDBContainer(
            DockerImageName.parse("mongo:7.0"));

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongoDBContainer::getReplicaSetUrl);
    }

    @Autowired
    protected MongoTemplate mongoTemplate;

    /**
     * Drop all collections after each test method for full isolation.
     */
    @AfterEach
    void cleanUp() {
        mongoTemplate.getDb().listCollectionNames()
                .forEach(name -> mongoTemplate.dropCollection(name));
    }
}
