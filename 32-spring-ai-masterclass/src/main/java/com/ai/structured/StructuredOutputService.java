package com.ai.structured;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

/**
 * StructuredOutputService — demonstrates Spring AI's structured output feature.
 *
 * ChatClient.entity(Class<T>) instructs the model to respond as valid JSON
 * that Spring AI automatically deserializes into the target type.
 */
@Service
public class StructuredOutputService {

    private final ChatClient chatClient;

    public StructuredOutputService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /** Ask the model to produce a structured MovieReview. */
    public MovieReview reviewMovie(String movieTitle) {
        return chatClient.prompt()
                .system("You are a film critic. Respond ONLY with valid JSON matching the requested schema.")
                .user("Write a detailed review for the movie: " + movieTitle)
                .call()
                .entity(MovieReview.class);
    }

    /** Ask the model to produce a structured Recipe. */
    public Recipe generateRecipe(String dishName) {
        return chatClient.prompt()
                .system("You are a chef. Respond ONLY with valid JSON matching the requested schema.")
                .user("Generate a recipe for: " + dishName)
                .call()
                .entity(Recipe.class);
    }

    /** Extract sentiment as a simple record. */
    public SentimentResult analyzeSentiment(String text) {
        return chatClient.prompt()
                .system("Analyze the sentiment of the given text. " +
                        "Respond ONLY with valid JSON matching the requested schema.")
                .user("Analyze sentiment of: " + text)
                .call()
                .entity(SentimentResult.class);
    }
}
