package com.ai.structured;

import java.util.List;

/**
 * MovieReview — structured output record.
 * The LLM will be asked to produce JSON that maps directly to this record.
 */
public record MovieReview(
        String title,
        String director,
        int year,
        double rating,          // 0.0 - 10.0
        String summary,
        List<String> pros,
        List<String> cons,
        String recommendation   // "must watch" | "worth watching" | "skip"
) {}
