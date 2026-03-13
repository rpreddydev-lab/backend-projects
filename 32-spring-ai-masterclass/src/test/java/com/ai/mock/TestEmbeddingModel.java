package com.ai.mock;

import org.springframework.ai.embedding.AbstractEmbeddingModel;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.util.List;

/**
 * Minimal mock EmbeddingModel for unit tests.
 * Returns deterministic fixed-dimension vectors based on text hash.
 */
public class TestEmbeddingModel extends AbstractEmbeddingModel {

    private static final int DIMENSIONS = 8;

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> embeddings = new java.util.ArrayList<>();
        for (int i = 0; i < request.getInstructions().size(); i++) {
            embeddings.add(new Embedding(buildVector(request.getInstructions().get(i)), i));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(String text) {
        return buildVector(text);
    }

    @Override
    public float[] embed(org.springframework.ai.document.Document document) {
        return buildVector(document.getText() != null ? document.getText() : "");
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    private float[] buildVector(String text) {
        float[] v = new float[DIMENSIONS];
        int hash = text.hashCode();
        for (int i = 0; i < DIMENSIONS; i++) {
            v[i] = ((hash >> i) & 0xFF) / 255.0f;
        }
        return v;
    }
}
