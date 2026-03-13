package com.mongodb;

import com.mongodb.config.MongoConverterConfig;
import com.mongodb.dto.CategorySalesResult;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AggregationTest — verifies MongoTemplate aggregation pipeline and
 * findAndModify / upsert operations using a real MongoDB instance.
 *
 * Uses its own @Import(ProductService.class) because @DataMongoTest does
 * not load @Service beans by default.
 */
@DataMongoTest
@Testcontainers
@Import({MongoConverterConfig.class, ProductService.class})
class AggregationTest {

    @Container
    static MongoDBContainer mongoDBContainer = new MongoDBContainer(
            DockerImageName.parse("mongo:7.0"));

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongoDBContainer::getReplicaSetUrl);
    }

    @Autowired ProductService productService;
    @Autowired ProductRepository productRepository;
    @Autowired TagRepository tagRepository;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        tagRepository.deleteAll();

        Category elec = new Category("Electronics", "ELECTRONICS");
        Category peri = new Category("Peripherals",  "PERIPHERALS");
        Category book = new Category("Books",        "BOOKS");

        productRepository.save(new Product("Laptop A",    "Fast laptop",   "L001", new BigDecimal("1200.00"), 5, elec));
        productRepository.save(new Product("Laptop B",    "Budget laptop", "L002", new BigDecimal("800.00"),  8, elec));
        productRepository.save(new Product("Mouse Pro",   "Ergonomic",     "M001", new BigDecimal("60.00"),  30, peri));
        productRepository.save(new Product("Keyboard X",  "Mechanical",    "K001", new BigDecimal("120.00"), 20, peri));
        productRepository.save(new Product("Java Book",   "Spring guide",  "B001", new BigDecimal("45.00"),  100, book));
    }

    // ─── Aggregation: category stats ─────────────────────────────────────────

    @Test
    void aggregateCategoryStats_returnsOneRowPerCategory() {
        List<CategorySalesResult> stats = productService.aggregateCategoryStats();
        assertThat(stats).hasSize(3);
    }

    @Test
    void aggregateCategoryStats_computesCorrectProductCount() {
        List<CategorySalesResult> stats = productService.aggregateCategoryStats();

        CategorySalesResult electronics = stats.stream()
                .filter(s -> "ELECTRONICS".equals(s.getCategoryCode()))
                .findFirst().orElseThrow();
        assertThat(electronics.getTotalProducts()).isEqualTo(2);

        CategorySalesResult books = stats.stream()
                .filter(s -> "BOOKS".equals(s.getCategoryCode()))
                .findFirst().orElseThrow();
        assertThat(books.getTotalProducts()).isEqualTo(1);
    }

    @Test
    void aggregateCategoryStats_computesAveragePrice() {
        List<CategorySalesResult> stats = productService.aggregateCategoryStats();

        CategorySalesResult electronics = stats.stream()
                .filter(s -> "ELECTRONICS".equals(s.getCategoryCode()))
                .findFirst().orElseThrow();
        // average of 1200 and 800 = 1000
        assertThat(electronics.getAveragePrice()).isEqualTo(1000.0);
    }

    @Test
    void aggregateCategoryStats_computesMinMaxPrice() {
        List<CategorySalesResult> stats = productService.aggregateCategoryStats();

        CategorySalesResult elec = stats.stream()
                .filter(s -> "ELECTRONICS".equals(s.getCategoryCode()))
                .findFirst().orElseThrow();

        assertThat(elec.getMinPrice()).isEqualByComparingTo(new BigDecimal("800.00"));
        assertThat(elec.getMaxPrice()).isEqualByComparingTo(new BigDecimal("1200.00"));
    }

    // ─── Aggregation: most expensive per category ─────────────────────────────

    @Test
    void findMostExpensivePerCategory_returnsOnePerCategory() {
        List<Product> topProducts = productService.findMostExpensivePerCategory();
        assertThat(topProducts).hasSize(3);
    }

    @Test
    void findMostExpensivePerCategory_returnsHighestPriceInElectronics() {
        List<Product> topProducts = productService.findMostExpensivePerCategory();
        Product topElec = topProducts.stream()
                .filter(p -> p.getCategory() != null
                          && "ELECTRONICS".equals(p.getCategory().getCode()))
                .findFirst().orElseThrow();
        assertThat(topElec.getPrice()).isEqualByComparingTo(new BigDecimal("1200.00"));
    }

    // ─── MongoTemplate: findAndModify ────────────────────────────────────────

    @Test
    void decrementStock_updatesStockAtomically() {
        Optional<Product> updated = productService.decrementStock("M001", 5);
        assertThat(updated).isPresent();
        assertThat(updated.get().getStock()).isEqualTo(25); // 30 - 5
    }

    @Test
    void decrementStock_returnsEmpty_whenInsufficientStock() {
        // M001 has 30 — requesting 100 should fail
        Optional<Product> result = productService.decrementStock("M001", 100);
        assertThat(result).isEmpty();

        // Stock should be unchanged
        Product unchanged = productRepository.findBySku("M001").orElseThrow();
        assertThat(unchanged.getStock()).isEqualTo(30);
    }

    // ─── MongoTemplate: upsert ────────────────────────────────────────────────

    @Test
    void upsertStock_updatesExistingProduct() {
        productService.upsertStock("L001", 99);
        Product updated = productRepository.findBySku("L001").orElseThrow();
        assertThat(updated.getStock()).isEqualTo(99);
    }
}
