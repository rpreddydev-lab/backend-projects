package com.ai.rag;

import java.util.List;

/** Response DTO for RAG queries. */
public record RagResponse(
        String answer,
        List<String> sources,
        String question
) {}
