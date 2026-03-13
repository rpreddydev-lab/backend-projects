package com.ai;

import com.ai.embedding.EmbeddingService;
import org.junit.jupiter.api.Test;
import com.ai.mock.TestEmbeddingModel;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * EmbeddingService tests using MockEmbeddingModel.
 */
class EmbeddingServiceTest {

    private final EmbeddingService service = new EmbeddingService(new TestEmbeddingModel());

    @Test
    void embed_returnNonEmptyVector() {
        float[] vector = service.embed("Hello world");
        assertThat(vector).isNotEmpty();
    }

    @Test
    void embedBatch_returnsEmbeddingResponse() {
        EmbeddingResponse response = service.embedBatch(List.of("text1", "text2"));
        assertThat(response).isNotNull();
        assertThat(response.getResults()).hasSize(2);
    }

    @Test
    void cosineSimilarity_sameText_closeTo1() {
        double similarity = service.cosineSimilarity("hello", "hello");
        // MockEmbeddingModel returns deterministic vectors, same input → same vector → similarity 1
        assertThat(similarity).isGreaterThan(0.9);
    }

    @Test
    void cosineSimilarity_returnsValueInRange() {
        double similarity = service.cosineSimilarity("cat", "dog");
        assertThat(similarity).isBetween(-1.0, 1.0);
    }
}
