package com.ai;

import com.ai.mock.TestChatModel;
import com.ai.mock.TestEmbeddingModel;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
    "spring.ai.openai.api-key=test-key",
    "spring.main.allow-bean-definition-overriding=true",
    "spring.autoconfigure.exclude=" +
        "org.springframework.ai.autoconfigure.openai.OpenAiAutoConfiguration," +
        "org.springframework.ai.autoconfigure.ollama.OllamaAutoConfiguration," +
        "org.springframework.ai.vectorstore.pgvector.autoconfigure.PgVectorStoreAutoConfiguration"
})
class SpringAiApplicationTests {

    @TestConfiguration
    static class MockAiConfig {

        @Bean
        @Primary
        public ChatModel chatModel() {
            return new TestChatModel("mock response");
        }

        @Bean
        @Primary
        public EmbeddingModel embeddingModel() {
            return new TestEmbeddingModel();
        }
    }

    @Test
    void contextLoads() {
    }
}
