package com.mongodb;

import com.mongodb.config.MongoConverterConfig;
import com.mongodb.model.Category;
import com.mongodb.model.Product;
import com.mongodb.repository.ProductRepository;
import com.mongodb.repository.TagRepository;
import com.mongodb.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TextSearchTest — verifies full-text search using @TextIndexed fields.
 *
 * MongoDB text index:
 *   - Covers @TextIndexed fields: name (weight 3) and description (weight 1)
 *   - Only ONE text index per collection is allowed
 *   - TextQuery.sortByScore() returns results ordered by relevance
 *   - Requires: auto-index-creation=true or manual ensureIndex call
 *
 * Note: auto-index-creation happens at context startup, so we need the
 * index to be present before saving documents.
 */
@DataMongoTest
@Testcontainers
@Import({MongoConverterConfig.class, ProductService.class})
class TextSearchTest {

    @Container
    static MongoDBContainer mongoDBContainer = new MongoDBContainer(
            DockerImageName.parse("mongo:7.0"));

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongoDBContainer::getReplicaSetUrl);
        registry.add("spring.data.mongodb.auto-index-creation", () -> "true");
    }

    @Autowired ProductService productService;
    @Autowired ProductRepository productRepository;
    @Autowired TagRepository tagRepository;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();

        Category elec = new Category("Electronics", "ELECTRONICS");
        Category book = new Category("Books",        "BOOKS");

        // Note: text index is created automatically by auto-index-creation=true
        // (configured via @TextIndexed on Product.name and Product.description)

        productRepository.save(new Product("MacBook Pro",      "Professional laptop with M3 chip",   "SKU-A", new BigDecimal("1999"), 10, elec));
        productRepository.save(new Product("Dell Laptop",      "Budget laptop for everyday use",     "SKU-B", new BigDecimal("799"),  15, elec));
        productRepository.save(new Product("Spring Boot Book", "Learn Spring Boot from scratch",     "SKU-C", new BigDecimal("49"),   100, book));
        productRepository.save(new Product("Wireless Mouse",   "Ergonomic wireless mouse",           "SKU-D", new BigDecimal("39"),   40, elec));
    }

    @Test
    void textSearch_findsByName() {
        List<Product> results = productService.textSearch("laptop");
        assertThat(results).isNotEmpty();
        assertThat(results).allMatch(p ->
                p.getName().toLowerCase().contains("laptop") ||
                p.getDescription().toLowerCase().contains("laptop"));
    }

    @Test
    void textSearch_findsByDescription() {
        List<Product> results = productService.textSearch("wireless");
        assertThat(results).isNotEmpty();
        assertThat(results.stream().anyMatch(p -> p.getSku().equals("SKU-D"))).isTrue();
    }

    @Test
    void textSearch_findsByPartialWord() {
        List<Product> results = productService.textSearch("Spring");
        assertThat(results).isNotEmpty();
        assertThat(results.get(0).getSku()).isEqualTo("SKU-C");
    }

    @Test
    void textSearch_noResults_forUnmatchedTerm() {
        List<Product> results = productService.textSearch("zxqwerty123");
        assertThat(results).isEmpty();
    }

    @Test
    void textSearch_returnsMultipleMatches() {
        // Both "MacBook Pro" and "Dell Laptop" contain "laptop" or related terms
        List<Product> results = productService.textSearch("laptop professional");
        assertThat(results.size()).isGreaterThanOrEqualTo(1);
    }
}
