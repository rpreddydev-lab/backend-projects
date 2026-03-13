package com.ai.embedding;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/embeddings")
public class EmbeddingController {

    private final EmbeddingService embeddingService;

    public EmbeddingController(EmbeddingService embeddingService) {
        this.embeddingService = embeddingService;
    }

    /** POST /api/embeddings  body: { "text": "..." } → returns dimension count */
    @PostMapping
    public Map<String, Object> embed(@RequestBody Map<String, String> body) {
        float[] vector = embeddingService.embed(body.get("text"));
        return Map.of("dimensions", vector.length, "preview", previewVector(vector));
    }

    /** POST /api/embeddings/similarity  body: { "text1": "...", "text2": "..." } */
    @PostMapping("/similarity")
    public Map<String, Object> similarity(@RequestBody Map<String, String> body) {
        double score = embeddingService.cosineSimilarity(body.get("text1"), body.get("text2"));
        return Map.of("similarity", score,
                "interpretation", interpret(score));
    }

    private List<Float> previewVector(float[] v) {
        List<Float> result = new java.util.ArrayList<>();
        for (int i = 0; i < Math.min(5, v.length); i++) result.add(v[i]);
        return result;
    }

    private String interpret(double score) {
        if (score > 0.9)  return "very similar";
        if (score > 0.7)  return "similar";
        if (score > 0.4)  return "somewhat related";
        return "different";
    }
}
