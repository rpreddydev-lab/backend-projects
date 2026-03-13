package com.ai.rag;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * RagService — Retrieval-Augmented Generation.
 *
 * Flow:
 *  1. User submits a question
 *  2. Question is embedded → similar docs retrieved from VectorStore
 *  3. Retrieved context is stuffed into the prompt
 *  4. ChatModel produces an answer grounded in the retrieved docs
 *
 * Two approaches are demonstrated:
 *  A. Manual retrieval + prompt stuffing (full transparency)
 *  B. QuestionAnswerAdvisor (Spring AI built-in advisor, cleaner API)
 */
@Service
public class RagService {

    private final ChatClient chatClient;
    private final VectorStore vectorStore;

    public RagService(ChatClient chatClient, VectorStore vectorStore) {
        this.chatClient  = chatClient;
        this.vectorStore = vectorStore;
    }

    /**
     * Manual RAG: retrieve docs, build prompt, call model.
     */
    public RagResponse queryManual(String question, int topK) {
        // 1. Retrieve similar documents
        List<Document> docs = vectorStore.similaritySearch(
                SearchRequest.builder().query(question).topK(topK).build());

        if (docs.isEmpty()) {
            return new RagResponse(
                    "I could not find relevant information in the knowledge base.",
                    List.of(), question);
        }

        // 2. Build context block
        String context = docs.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n---\n\n"));

        // 3. Augmented prompt
        String augmentedPrompt = """
                Use ONLY the following context to answer the question.
                If the answer is not in the context, say "I don't know based on available information."
                
                Context:
                %s
                
                Question: %s
                """.formatted(context, question);

        String answer = chatClient.prompt()
                .system("You are a precise assistant that answers only from provided context.")
                .user(augmentedPrompt)
                .call()
                .content();

        List<String> sources = docs.stream()
                .map(d -> (String) d.getMetadata().getOrDefault("source", "unknown"))
                .distinct()
                .toList();

        return new RagResponse(answer, sources, question);
    }

    /**
     * Advisor-based RAG: Spring AI QuestionAnswerAdvisor handles retrieval automatically.
     */
    public String queryWithAdvisor(String question) {
        return chatClient.prompt()
                .advisors(new QuestionAnswerAdvisor(vectorStore,
                        SearchRequest.builder().query(question).topK(4).build()))
                .user(question)
                .call()
                .content();
    }

    /** Just retrieve documents without generating an answer — useful for search. */
    public List<Document> search(String query, int topK) {
        return vectorStore.similaritySearch(
                SearchRequest.builder().query(query).topK(topK).build());
    }
}
