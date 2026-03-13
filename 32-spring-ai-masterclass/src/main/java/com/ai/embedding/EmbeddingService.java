package com.ai.embedding;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * EmbeddingService — wraps EmbeddingModel for:
 *  1. Single text → float[] vector
 *  2. Batch texts → list of float[]
 *  3. Cosine similarity between two texts
 */
@Service
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    /** Embed a single piece of text. */
    public float[] embed(String text) {
        return embeddingModel.embed(text);
    }

    /** Embed multiple texts in one request. */
    public EmbeddingResponse embedBatch(List<String> texts) {
        return embeddingModel.call(new EmbeddingRequest(texts, null));
    }

    /** Cosine similarity in [−1, 1]. Values close to 1 = semantically similar. */
    public double cosineSimilarity(String text1, String text2) {
        float[] v1 = embed(text1);
        float[] v2 = embed(text2);
        return cosineSimilarity(v1, v2);
    }

    private double cosineSimilarity(float[] a, float[] b) {
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot   += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0 || normB == 0) return 0.0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
