package com.testing.contract;

import com.testing.dto.OrderItemRequest;
import com.testing.dto.OrderRequest;
import com.testing.dto.ProductRequest;
import com.testing.dto.UserRequest;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;

/**
 * Base class for auto-generated Spring Cloud Contract producer tests.
 *
 * The spring-cloud-contract-maven-plugin generates a test class that:
 *  1. Extends this base class
 *  2. Has one test method per contract file
 *  3. Calls RestAssuredMockMvc.given()...verify() using the contract's request/response
 *
 * This base class is responsible for:
 *  - Starting the full Spring context
 *  - Seeding the database with enough data to satisfy the contract (order id=1)
 *  - Wiring RestAssuredMockMvc to the real WebApplicationContext
 *
 * Plugin configuration needed in pom.xml (already present):
 * <plugin>
 *   <groupId>org.springframework.cloud</groupId>
 *   <artifactId>spring-cloud-contract-maven-plugin</artifactId>
 *   <configuration>
 *     <baseClassForTests>com.testing.contract.OrderContractBase</baseClassForTests>
 *   </configuration>
 * </plugin>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("test")
public abstract class OrderContractBase {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private com.testing.repository.UserRepository userRepository;

    @Autowired
    private com.testing.repository.ProductRepository productRepository;

    @Autowired
    private com.testing.repository.OrderRepository orderRepository;

    @Autowired
    private com.testing.service.UserService userService;

    @Autowired
    private com.testing.service.ProductService productService;

    @Autowired
    private com.testing.service.OrderService orderService;

    @BeforeEach
    void setup() {
        // Clean up before each generated test
        orderRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        // Seed data so order with id=1 (first inserted) exists for the contract
        var user = userService.create(new UserRequest("Contract User", "contract@example.com"));
        var product = productService.create(new ProductRequest("Contract Product",
                new BigDecimal("100.00"), 10));
        orderService.create(new OrderRequest(user.id(),
                List.of(new OrderItemRequest(product.id(), 1))));

        // Wire RestAssuredMockMvc with the full WebApplicationContext including security
        RestAssuredMockMvc.webAppContextSetup(context);
    }
}
