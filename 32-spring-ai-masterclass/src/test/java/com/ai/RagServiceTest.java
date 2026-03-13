package com.ai;

import com.ai.rag.DocumentService;
import com.ai.rag.RagResponse;
import com.ai.rag.RagService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import com.ai.mock.TestChatModel;
import com.ai.mock.TestEmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RAG pipeline tests — ingest documents then query.
 * Uses SimpleVectorStore + MockEmbeddingModel (no external services).
 */
class RagServiceTest {

    private VectorStore buildVectorStore() {
        return SimpleVectorStore.builder(new TestEmbeddingModel()).build();
    }

    private RagService buildRagService(VectorStore store, String mockAnswer) {
        TestChatModel mockModel = new TestChatModel(mockAnswer);
        ChatClient chatClient = ChatClient.builder(mockModel).build();
        return new RagService(chatClient, store);
    }

    @Test
    void ingestAndSearch_findsDocuments() {
        VectorStore store = buildVectorStore();
        DocumentService docService = new DocumentService(store);

        docService.ingest("Spring AI is a framework for building AI applications.", Map.of("source", "docs"));
        docService.ingest("It supports OpenAI, Ollama, and other providers.", Map.of("source", "docs"));

        RagService ragService = buildRagService(store, "Spring AI supports multiple providers.");
        List<?> results = ragService.search("Spring AI", 4);
        assertThat(results).isNotEmpty();
    }

    @Test
    void queryManual_returnsAnswer_whenDocsPresent() {
        VectorStore store = buildVectorStore();
        DocumentService docService = new DocumentService(store);

        docService.ingest("The capital of France is Paris.", Map.of("source", "geography"));

        RagService ragService = buildRagService(store, "Paris is the capital of France.");
        RagResponse response = ragService.queryManual("What is the capital of France?", 2);

        assertThat(response.answer()).isEqualTo("Paris is the capital of France.");
        assertThat(response.question()).isEqualTo("What is the capital of France?");
    }

    @Test
    void queryManual_returnsNotFoundMessage_whenNoDocs() {
        VectorStore store = buildVectorStore();
        RagService ragService = buildRagService(store, "I don't know.");

        RagResponse response = ragService.queryManual("Random unknown question?", 4);
        assertThat(response.answer()).contains("could not find");
    }

    @Test
    void ingestBatch_storesAllDocuments() {
        VectorStore store = buildVectorStore();
        DocumentService docService = new DocumentService(store);

        List<String> ids = docService.ingestBatch(
                List.of("Document A content", "Document B content", "Document C content"),
                "batch-source");

        assertThat(ids).hasSize(3);

        List<?> results = buildRagService(store, "found").search("Document", 5);
        assertThat(results).hasSize(3);
    }

    @Test
    void queryWithAdvisor_returnsContent() {
        VectorStore store = buildVectorStore();
        DocumentService docService = new DocumentService(store);
        docService.ingest("Advisor-based RAG test content.", Map.of("source", "test"));

        RagService ragService = buildRagService(store, "Advisor response.");
        String answer = ragService.queryWithAdvisor("Tell me about advisors");
        assertThat(answer).isNotBlank();
    }
}
