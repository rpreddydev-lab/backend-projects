package com.ai.mock;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * Minimal mock ChatModel for unit tests — no real AI calls.
 */
public class TestChatModel implements ChatModel {

    private final String fixedResponse;

    public TestChatModel(String fixedResponse) {
        this.fixedResponse = fixedResponse;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        Generation generation = new Generation(
                new AssistantMessage(fixedResponse),
                ChatGenerationMetadata.NULL);
        return new ChatResponse(List.of(generation));
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.just(call(prompt));
    }
}
