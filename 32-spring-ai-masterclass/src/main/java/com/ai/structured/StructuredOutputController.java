package com.ai.structured;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/structured")
public class StructuredOutputController {

    private final StructuredOutputService service;

    public StructuredOutputController(StructuredOutputService service) {
        this.service = service;
    }

    /** POST /api/structured/movie  body: { "title": "Inception" } */
    @PostMapping("/movie")
    public MovieReview reviewMovie(@RequestBody Map<String, String> body) {
        return service.reviewMovie(body.get("title"));
    }

    /** POST /api/structured/recipe  body: { "dish": "Spaghetti Carbonara" } */
    @PostMapping("/recipe")
    public Recipe generateRecipe(@RequestBody Map<String, String> body) {
        return service.generateRecipe(body.get("dish"));
    }

    /** POST /api/structured/sentiment  body: { "text": "I love this product!" } */
    @PostMapping("/sentiment")
    public SentimentResult sentiment(@RequestBody Map<String, String> body) {
        return service.analyzeSentiment(body.get("text"));
    }
}
