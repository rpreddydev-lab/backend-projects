package com.mongodb;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

/**
 * Spring Data MongoDB Masterclass.
 *
 * Demonstrates:
 * - @Document, @Id, @Field, @Indexed, @CompoundIndex
 * - @TextIndexed + TextQuery (full-text search)
 * - Geospatial: GeoJsonPoint, 2dsphere index, near()/within()
 * - Embedded documents vs @DBRef references
 * - MongoRepository: derived queries, @Query with JSON filter
 * - MongoTemplate: fine-grained ops, upsert, findAndModify, aggregation
 * - Aggregation pipeline: $match, $group, $project, $sort, $lookup
 * - @CreatedDate / @LastModifiedDate via @EnableMongoAuditing
 * - Pagination with Pageable
 * - Testcontainers for isolated tests
 *
 * MongoCustomConversions (in MongoConverterConfig): stores BigDecimal as
 * MongoDB Decimal128 so that aggregation arithmetic and range queries work.
 */
@SpringBootApplication
@EnableMongoAuditing
public class SpringDataMongoApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpringDataMongoApplication.class, args);
    }
}
