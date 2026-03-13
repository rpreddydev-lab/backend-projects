package com.ai.rag;

import org.springframework.ai.document.Document;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rag")
public class RagController {

    private final DocumentService documentService;
    private final RagService      ragService;

    public RagController(DocumentService documentService, RagService ragService) {
        this.documentService = documentService;
        this.ragService      = ragService;
    }

    /** POST /api/rag/ingest  body: { "content": "...", "source": "...", "title": "..." } */
    @PostMapping("/ingest")
    public Map<String, String> ingest(@RequestBody Map<String, Object> body) {
        String content = (String) body.get("content");
        String id = documentService.ingest(content, Map.of(
                "source", body.getOrDefault("source", "api"),
                "title",  body.getOrDefault("title", "untitled")));
        return Map.of("id", id, "status", "ingested");
    }

    /** POST /api/rag/ingest/batch  body: { "texts": [...], "source": "..." } */
    @PostMapping("/ingest/batch")
    public Map<String, Object> ingestBatch(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<String> texts = (List<String>) body.get("texts");
        String source = (String) body.getOrDefault("source", "api");
        List<String> ids = documentService.ingestBatch(texts, source);
        return Map.of("ids", ids, "count", ids.size());
    }

    /** POST /api/rag/query  body: { "question": "...", "topK": 4 } */
    @PostMapping("/query")
    public RagResponse query(@RequestBody Map<String, Object> body) {
        String question = (String) body.get("question");
        int topK = body.containsKey("topK") ? (int) body.get("topK") : 4;
        return ragService.queryManual(question, topK);
    }

    /** POST /api/rag/query/advisor  body: { "question": "..." } */
    @PostMapping("/query/advisor")
    public Map<String, String> queryAdvisor(@RequestBody Map<String, String> body) {
        String answer = ragService.queryWithAdvisor(body.get("question"));
        return Map.of("answer", answer);
    }

    /** GET /api/rag/search?query=...&topK=4 */
    @GetMapping("/search")
    public List<Map<String, Object>> search(
            @RequestParam String query,
            @RequestParam(defaultValue = "4") int topK) {
        return ragService.search(query, topK).stream()
                .map(d -> Map.of(
                        "content",  (Object) truncate(d.getText(), 200),
                        "metadata", d.getMetadata()))
                .toList();
    }

    private String truncate(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }
}
