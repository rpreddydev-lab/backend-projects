package com.ai.structured;

import java.util.List;

/** Structured output for a recipe. */
public record Recipe(
        String name,
        String cuisine,
        int prepTimeMinutes,
        int cookTimeMinutes,
        int servings,
        List<String> ingredients,
        List<String> steps,
        String difficulty        // "easy" | "medium" | "hard"
) {}
