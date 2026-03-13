package com.ai.structured;

/** Sentiment analysis structured output. */
public record SentimentResult(
        String sentiment,   // "positive" | "negative" | "neutral" | "mixed"
        double confidence,  // 0.0 - 1.0
        String explanation
) {}
