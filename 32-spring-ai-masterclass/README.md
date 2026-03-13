# 32 — Spring AI Masterclass

## What & Why

| Question | Answer |
|----------|--------|
| **What is this project?** | A comprehensive guide to Spring AI — covering ChatClient, PromptTemplates, streaming, conversation memory, structured output (entity binding), function calling (tool use), RAG (Retrieval-Augmented Generation), vector stores, and embeddings. |
| **Why does it matter?** | Spring AI provides a portable abstraction over LLM providers (OpenAI, Ollama, Azure, etc.) — write once, switch providers via configuration. |
| **Core framework** | Spring AI 1.0 (`spring-ai-bom`), OpenAI, Ollama |
| **Port** | `8104` |
| **Dependencies** | `spring-ai-openai-spring-boot-starter`, `spring-ai-ollama-spring-boot-starter`, `spring-ai-pgvector-store-spring-boot-starter` |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Configuration](#configuration)
4. [ChatClient Setup](#chatclient-setup)
5. [Simple Chat & PromptTemplate](#simple-chat--prompttemplate)
6. [Streaming Chat](#streaming-chat)
7. [Conversation Memory](#conversation-memory)
8. [Structured Output (Entity Binding)](#structured-output-entity-binding)
9. [Function Calling (Tool Use)](#function-calling-tool-use)
10. [Embeddings](#embeddings)
11. [RAG — Retrieval-Augmented Generation](#rag--retrieval-augmented-generation)
12. [Vector Store](#vector-store)
13. [API Reference](#api-reference)
14. [Running the Project](#running-the-project)
15. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
┌───────────────────────────────────────────────────────────────┐
│                    Spring AI Masterclass                       │
│                                                               │
│  HTTP ──► ChatController        ──► ChatService              │
│           StructuredController  ──► StructuredOutputService  │
│           FunctionController    ──► FunctionCallingService   │
│           RagController         ──► RagService               │
│           EmbeddingController   ──► EmbeddingService         │
│                                                               │
│  ┌─────────────────────────────────────────────────────────┐ │
│  │              ChatClient (Spring AI)                      │ │
│  │                                                          │ │
│  │  .prompt()                                               │ │
│  │    .system("...")                                        │ │
│  │    .user("...")                                          │ │
│  │    .advisors(QuestionAnswerAdvisor, MemoryAdvisor)       │ │
│  │    .functions("weather", "stockPrice")                   │ │
│  │    .call()                                               │ │
│  │      .content()      → String                           │ │
│  │      .entity(T.class)→ T (structured output)            │ │
│  │      .chatResponse() → ChatResponse (full metadata)      │ │
│  │    .stream()                                             │ │
│  │      .content()      → Flux<String>                     │ │
│  └────────────────────┬────────────────────────────────────┘ │
│                       │                                       │
│          ┌────────────┼─────────────┐                        │
│          ▼            ▼             ▼                        │
│     OpenAI        Ollama        pgvector                     │
│     (gpt-4o)    (llama3.2)    (VectorStore)                  │
└───────────────────────────────────────────────────────────────┘
```

---

## Project Structure

```
src/main/java/com/ai/
├── config/
│   ├── AiConfig.java              # ChatClient beans, memory config
│   └── VectorStoreConfig.java     # SimpleVectorStore setup
├── chat/
│   ├── ChatService.java           # Simple, template, memory, streaming
│   └── ChatController.java
├── structured/
│   ├── StructuredOutputService.java  # .entity(T.class) binding
│   ├── MovieReview.java
│   ├── Recipe.java
│   └── SentimentResult.java
├── function/
│   ├── FunctionConfig.java          # @Bean weather/stock functions
│   ├── WeatherFunction.java         # Function<Request, Response>
│   ├── FunctionCallingService.java
│   └── FunctionCallingController.java
├── rag/
│   ├── DocumentService.java        # Load docs into vector store
│   ├── RagService.java             # Manual RAG + QuestionAnswerAdvisor
│   ├── RagController.java
│   └── RagResponse.java
└── embedding/
    ├── EmbeddingService.java
    └── EmbeddingController.java
```

---

## Configuration

```yaml
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY:your-api-key-here}
      chat:
        options:
          model: gpt-4o
          temperature: 0.7
      embedding:
        options:
          model: text-embedding-ada-002
    ollama:
      base-url: http://localhost:11434
      chat:
        options:
          model: llama3.2
```

> **Provider portability:** The `ChatClient` abstraction is provider-agnostic. Switching from OpenAI to Ollama only requires changing the `spring.ai.*` configuration — no code changes.

---

## ChatClient Setup

```java
@Configuration
public class AiConfig {

    /**
     * Default ChatClient — uses the auto-configured OpenAI or Ollama model.
     * System prompt sets the assistant persona.
     */
    @Bean
    @Primary
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder
            .defaultSystem("You are a helpful, concise AI assistant. Answer clearly and accurately.")
            .build();
    }

    /**
     * In-memory conversation store — keeps history per conversationId.
     */
    @Bean
    public InMemoryChatMemory chatMemory() {
        return new InMemoryChatMemory();
    }

    /**
     * Memory-aware ChatClient — wraps MessageChatMemoryAdvisor.
     * Automatically injects past messages into every prompt.
     */
    @Bean("memoryChatClient")
    public ChatClient memoryChatClient(ChatClient.Builder builder,
                                        InMemoryChatMemory chatMemory) {
        return builder
            .defaultSystem("You are a helpful AI assistant with memory.")
            .defaultAdvisors(new MessageChatMemoryAdvisor(chatMemory))
            .build();
    }
}
```

---

## Simple Chat & PromptTemplate

```java
@Service
public class ChatService {

    // ── Simple chat ──────────────────────────────────────────────────────
    public String chat(String userMessage) {
        return chatClient.prompt()
            .user(userMessage)
            .call()
            .content();
    }

    // ── PromptTemplate — variable substitution ────────────────────────────
    public String explainTopic(String topic, String level) {
        PromptTemplate template = new PromptTemplate(
            "Explain {topic} to someone with {level} level knowledge. Keep it under 150 words.");

        Prompt prompt = template.create(Map.of("topic", topic, "level", level));
        return chatClient.prompt(prompt).call().content();
    }

    // ── Custom system prompt override ──────────────────────────────────────
    public String chatWithSystem(String systemPrompt, String userMessage) {
        return chatClient.prompt()
            .system(systemPrompt)
            .user(userMessage)
            .call()
            .content();
    }

    // ── Full ChatResponse (includes usage, model, etc.) ────────────────────
    public ChatResponse chatFull(String userMessage) {
        return chatClient.prompt()
            .user(userMessage)
            .call()
            .chatResponse();
        // response.getMetadata().getUsage().getTotalTokens()
        // response.getMetadata().getModel()
    }
}
```

---

## Streaming Chat

```java
public Flux<String> stream(String userMessage) {
    return chatClient.prompt()
        .user(userMessage)
        .stream()
        .content();   // Flux<String> — one emission per token chunk
}
```

### Controller (Server-Sent Events)

```java
@GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public Flux<String> stream(@RequestParam String message) {
    return chatService.stream(message);
}
```

> **Server-Sent Events (SSE):** `produces = MediaType.TEXT_EVENT_STREAM_VALUE` makes Spring write each Flux emission as an SSE event. The browser/client sees tokens as they are generated — no waiting for the full response.

---

## Conversation Memory

```java
// Multi-turn conversation — conversationId maintains history
public String chatWithMemory(String conversationId, String userMessage) {
    return memoryChatClient.prompt()
        .user(userMessage)
        .advisors(a -> a.param(
            MessageChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY,
            conversationId))
        .call()
        .content();
}
```

### How Memory Works

```
Turn 1: user="My name is Alice"
  → prompt: [SystemMsg, UserMsg("My name is Alice")]
  → response: "Nice to meet you, Alice!"
  → stored in InMemoryChatMemory[conversationId]

Turn 2: user="What's my name?" (same conversationId)
  → MessageChatMemoryAdvisor injects history
  → prompt: [SystemMsg, UserMsg("My name is Alice"), AssistantMsg("Nice to meet you, Alice!"), UserMsg("What's my name?")]
  → response: "Your name is Alice."
```

---

## Structured Output (Entity Binding)

Spring AI can instruct the model to produce JSON and automatically deserialize it into a Java class.

```java
public MovieReview reviewMovie(String movieTitle) {
    return chatClient.prompt()
        .system("You are a film critic. Respond ONLY with valid JSON matching the requested schema.")
        .user("Write a detailed review for the movie: " + movieTitle)
        .call()
        .entity(MovieReview.class);   // ← deserializes JSON into MovieReview
}
```

### Record Classes

```java
public record MovieReview(
    String title,
    String director,
    int releaseYear,
    double rating,           // 0.0 - 10.0
    String summary,
    List<String> pros,
    List<String> cons,
    String recommendation    // "Must Watch", "Worth Watching", "Skip It"
) {}

public record Recipe(
    String name,
    String cuisine,
    int servings,
    int prepTimeMinutes,
    int cookTimeMinutes,
    List<String> ingredients,
    List<String> instructions,
    String difficulty         // "Easy", "Medium", "Hard"
) {}

public record SentimentResult(
    String sentiment,    // "POSITIVE", "NEGATIVE", "NEUTRAL", "MIXED"
    double confidence,   // 0.0 - 1.0
    String explanation,
    List<String> keyPhrases
) {}
```

> **How it works:** Spring AI generates a JSON schema from the target class and includes it in the system prompt. It then calls `ObjectMapper.readValue()` on the response. The `entity()` call handles schema generation, prompt injection, and deserialization automatically.

---

## Function Calling (Tool Use)

Function calling lets the LLM invoke Java functions when it needs real-time or computed data.

### Define the Function

```java
public class WeatherFunction implements Function<WeatherFunction.Request, WeatherFunction.Response> {

    public record Request(String city) {}

    public record Response(
        String city,
        double temperatureCelsius,
        String condition,
        int humidity
    ) {}

    @Override
    public Response apply(Request request) {
        // In production: call a real weather API
        return switch (request.city().toLowerCase()) {
            case "london"   -> new Response("London",   12.5, "Cloudy", 75);
            case "new york" -> new Response("New York", 18.0, "Sunny",  55);
            case "tokyo"    -> new Response("Tokyo",    22.3, "Partly Cloudy", 65);
            default         -> new Response(request.city(), 20.0, "Unknown", 60);
        };
    }
}
```

### Register as Spring Bean

```java
@Configuration
public class FunctionConfig {

    @Bean
    @Description("Get current weather for a city")   // Description sent to model
    public WeatherFunction currentWeather() {
        return new WeatherFunction();
    }
}
```

### Use in ChatClient

```java
public String chatWithWeather(String question) {
    return chatClient.prompt()
        .user(question)
        .functions("currentWeather")   // register available tools
        .call()
        .content();
}
```

### Function Calling Flow

```
User: "What's the weather in Tokyo and London?"
         │
         ▼
ChatClient sends prompt + function schema to LLM
         │
LLM decides to call currentWeather({city: "Tokyo"})
         │
Spring AI invokes WeatherFunction.apply(Request("Tokyo"))
         │
Response: {city: "Tokyo", temp: 22.3, condition: "Partly Cloudy"}
         │
Spring AI calls currentWeather({city: "London"})
         │
Response: {city: "London", temp: 12.5, condition: "Cloudy"}
         │
LLM synthesizes: "In Tokyo it's 22.3°C and partly cloudy.
                  In London it's 12.5°C and cloudy."
```

---

## Embeddings

```java
@Service
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;

    public float[] embed(String text) {
        return embeddingModel.embed(text);
    }

    public double cosineSimilarity(String text1, String text2) {
        float[] vec1 = embeddingModel.embed(text1);
        float[] vec2 = embeddingModel.embed(text2);
        return computeCosineSimilarity(vec1, vec2);
    }

    public String findMostSimilar(String query, List<String> candidates) {
        float[] queryVec = embeddingModel.embed(query);
        return candidates.stream()
            .max(Comparator.comparingDouble(c ->
                computeCosineSimilarity(queryVec, embeddingModel.embed(c))))
            .orElse(null);
    }
}
```

> **`text-embedding-ada-002`** produces 1536-dimensional float vectors. Cosine similarity between 0.0 and 1.0 — higher means more semantically similar.

---

## RAG — Retrieval-Augmented Generation

RAG grounds LLM answers in your own documents, preventing hallucination and enabling private knowledge bases.

### Manual RAG (Transparent)

```java
public RagResponse queryManual(String question, int topK) {

    // Step 1: Embed the question and search for similar documents
    List<Document> docs = vectorStore.similaritySearch(
        SearchRequest.builder().query(question).topK(topK).build());

    // Step 2: Build context block from retrieved documents
    String context = docs.stream()
        .map(Document::getText)
        .collect(Collectors.joining("\n\n---\n\n"));

    // Step 3: Augmented prompt — forces model to use only retrieved context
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
        .distinct().toList();

    return new RagResponse(answer, sources, question);
}
```

### QuestionAnswerAdvisor (Built-in)

```java
public String queryWithAdvisor(String question) {
    return chatClient.prompt()
        .advisors(new QuestionAnswerAdvisor(vectorStore,
            SearchRequest.builder().query(question).topK(4).build()))
        .user(question)
        .call()
        .content();
}
```

### RAG Flow

```
User question: "What are our refund policies?"
       │
       ▼
EmbeddingModel.embed(question) → float[1536]
       │
       ▼
VectorStore.similaritySearch(questionVector, topK=4)
       │ returns 4 most similar documents
       ▼
Augmented prompt:
  [Context: doc1 text | doc2 text | doc3 text | doc4 text]
  [Question: What are our refund policies?]
       │
       ▼
LLM generates answer grounded in retrieved context
       │
       ▼
Response + source document references
```

---

## Vector Store

```java
@Configuration
public class VectorStoreConfig {

    @Bean
    public VectorStore vectorStore(EmbeddingModel embeddingModel) {
        // SimpleVectorStore: in-memory, no external DB needed
        return SimpleVectorStore.builder(embeddingModel).build();
    }
}
```

### Loading Documents

```java
@Service
public class DocumentService {

    public void loadDocuments(List<String> texts, String source) {
        List<Document> documents = texts.stream()
            .map(text -> {
                Document doc = new Document(text);
                doc.getMetadata().put("source", source);
                return doc;
            })
            .toList();

        vectorStore.add(documents);
    }

    public void loadFromText(String text, String source, int chunkSize) {
        // Split large text into chunks
        TokenTextSplitter splitter = new TokenTextSplitter();
        List<Document> docs = splitter.apply(List.of(new Document(text)));
        docs.forEach(d -> d.getMetadata().put("source", source));
        vectorStore.add(docs);
    }
}
```

---

## API Reference

### Chat Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/chat` | Simple chat |
| `POST` | `/api/chat/explain` | Explain topic with template |
| `POST` | `/api/chat/system` | Chat with custom system prompt |
| `GET` | `/api/chat/stream` | Streaming chat (SSE) |
| `POST` | `/api/chat/memory/{conversationId}` | Multi-turn with memory |

### Structured Output

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/structured/movie-review` | Movie review as JSON |
| `POST` | `/api/structured/recipe` | Recipe as JSON |
| `POST` | `/api/structured/sentiment` | Sentiment analysis |

### RAG

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/rag/documents` | Load documents into vector store |
| `POST` | `/api/rag/query` | Query with manual RAG |
| `POST` | `/api/rag/query/advisor` | Query with QuestionAnswerAdvisor |
| `GET` | `/api/rag/search` | Semantic search only |

### cURL Examples

**Simple chat:**
```bash
curl -X POST http://localhost:8104/api/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "What is the capital of France?"}'
```

**Structured movie review:**
```bash
curl -X POST http://localhost:8104/api/structured/movie-review \
  -H "Content-Type: application/json" \
  -d '{"title": "Inception"}'
```

**Load documents for RAG:**
```bash
curl -X POST http://localhost:8104/api/rag/documents \
  -H "Content-Type: application/json" \
  -d '{
    "source": "company-policy",
    "texts": [
      "Our refund policy allows returns within 30 days of purchase.",
      "Products must be in original condition for a full refund."
    ]
  }'
```

**RAG query:**
```bash
curl -X POST "http://localhost:8104/api/rag/query?q=refund+policy"
```

---

## Running the Project

```bash
# Set OpenAI API key
export OPENAI_API_KEY=sk-...

# Or use Ollama (local, free)
# Install: https://ollama.ai
ollama pull llama3.2

cd /Users/raygapu/purushotham/projects/32-spring-ai-masterclass
./mvnw spring-boot:run
```

Application starts on port **8104**.

---

## Key Learning Points

| Concept | Key Insight |
|---------|-------------|
| **`ChatClient`** | High-level fluent API — abstracts over all LLM providers. Configure once, use anywhere |
| **Provider portability** | Change `spring.ai.openai` to `spring.ai.ollama` — same code runs on any model |
| **`PromptTemplate`** | Use `{variable}` placeholders with `template.create(Map.of())` — avoids string concatenation in prompts |
| **`.entity(T.class)`** | Spring AI generates JSON schema → adds to prompt → deserializes response. Zero boilerplate structured output |
| **Streaming + SSE** | `ChatClient.stream().content()` returns `Flux<String>` — combine with `MediaType.TEXT_EVENT_STREAM_VALUE` for real-time streaming |
| **`InMemoryChatMemory`** | Keyed by `conversationId` — inject via `MessageChatMemoryAdvisor`. Essential for multi-turn chatbots |
| **Function calling** | Implement `Function<Req, Resp>`, register as `@Bean` with `@Description`, reference by bean name in `.functions()` |
| **When LLM calls tools** | LLM decides when to invoke functions based on the question — Spring AI handles the back-and-forth automatically |
| **RAG fundamentals** | Embed question → similarity search → augment prompt → generate grounded answer. Prevents hallucination |
| **`QuestionAnswerAdvisor`** | Built-in advisor that automates the RAG retrieval + prompt augmentation step |
| **`SimpleVectorStore`** | In-memory vector store for development. Replace with `PgVectorStore` or `ChromaVectorStore` for production |
| **Document metadata** | Store `source` in `doc.getMetadata()` to return document citations in RAG responses |
| **Token budget** | Embeddings and context windows have token limits. Use `TokenTextSplitter` to chunk large documents before loading |
