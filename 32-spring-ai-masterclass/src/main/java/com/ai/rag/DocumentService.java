package com.ai.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * DocumentService — manages document ingestion into the VectorStore.
 *
 * In a real application you would load from files/URLs using
 * DocumentReader (PdfDocumentReader, TextReader, etc.).
 * Here we accept raw text strings for simplicity.
 */
@Service
public class DocumentService {

    private final VectorStore vectorStore;

    public DocumentService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /** Ingest a single text document with optional metadata. */
    public String ingest(String content, Map<String, Object> metadata) {
        String id = UUID.randomUUID().toString();
        Map<String, Object> meta = new java.util.HashMap<>(metadata);
        meta.put("id", id);
        Document doc = new Document(content, meta);
        vectorStore.add(List.of(doc));
        return id;
    }

    /** Ingest a list of plain text chunks. */
    public List<String> ingestBatch(List<String> texts, String source) {
        List<Document> docs = texts.stream()
                .map(t -> {
                    String id = UUID.randomUUID().toString();
                    return new Document(t, Map.of("source", source, "id", id));
                })
                .toList();
        vectorStore.add(docs);
        return docs.stream().map(d -> (String) d.getMetadata().get("id")).toList();
    }

    /** Delete documents by their IDs. */
    public void delete(List<String> ids) {
        vectorStore.delete(ids);
    }
}
