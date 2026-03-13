package com.elasticsearch;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Base class that starts a shared Elasticsearch Testcontainer for all integration tests.
 *
 * <p>The container is started once in a static block and shared across all test
 * classes in the JVM. Using withReuse() and a static block guarantees the container
 * is running before any Spring ApplicationContext is built, so all contexts get the
 * same URL and Spring's context cache works correctly.
 */
public abstract class ElasticsearchIntegrationTestBase {

    private static final String ES_IMAGE = "docker.elastic.co/elasticsearch/elasticsearch:8.12.1";

    static final ElasticsearchContainer esContainer;

    static {
        esContainer = new ElasticsearchContainer(DockerImageName.parse(ES_IMAGE))
                .withEnv("discovery.type", "single-node")
                .withEnv("xpack.security.enabled", "false")
                .withEnv("ES_JAVA_OPTS", "-Xms256m -Xmx256m");
        esContainer.start();
    }

    @DynamicPropertySource
    static void elasticsearchProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.elasticsearch.uris", esContainer::getHttpHostAddress);
        registry.add("spring.elasticsearch.username", () -> "");
        registry.add("spring.elasticsearch.password", () -> "");
    }
}
