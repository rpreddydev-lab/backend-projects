package com.ai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.InMemoryChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * AiConfig — sets up the primary ChatClient with a system prompt,
 * an in-memory conversation memory bean, and a memory-aware ChatClient.
 */
@Configuration
public class AiConfig {

    /**
     * Default ChatClient — no memory, simple prompt/response.
     */
    @Bean
    @Primary
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder
                .defaultSystem("You are a helpful, concise AI assistant. Answer clearly and accurately.")
                .build();
    }

    /**
     * InMemoryChatMemory — stores conversation history per conversationId.
     */
    @Bean
    public InMemoryChatMemory chatMemory() {
        return new InMemoryChatMemory();
    }

    /**
     * Memory-aware ChatClient — wraps memory via MessageChatMemoryAdvisor.
     */
    @Bean("memoryChatClient")
    public ChatClient memoryChatClient(ChatClient.Builder builder, InMemoryChatMemory chatMemory) {
        return builder
                .defaultSystem("You are a helpful AI assistant with memory. " +
                               "Remember the conversation history and refer back to it when relevant.")
                .defaultAdvisors(new MessageChatMemoryAdvisor(chatMemory))
                .build();
    }
}
