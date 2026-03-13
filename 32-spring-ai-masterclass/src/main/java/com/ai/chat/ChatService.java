package com.ai.chat;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.Map;

/**
 * ChatService — demonstrates:
 *  1. Simple chat (single prompt → response)
 *  2. PromptTemplate with variables
 *  3. System + user messages
 *  4. Streaming chat (Flux)
 *  5. Conversation memory (per conversationId)
 */
@Service
public class ChatService {

    private final ChatClient chatClient;
    private final ChatClient memoryChatClient;

    public ChatService(ChatClient chatClient,
                       @Qualifier("memoryChatClient") ChatClient memoryChatClient) {
        this.chatClient       = chatClient;
        this.memoryChatClient = memoryChatClient;
    }

    /** Simple single-turn prompt → response. */
    public String chat(String userMessage) {
        return chatClient.prompt()
                .user(userMessage)
                .call()
                .content();
    }

    /** PromptTemplate: fills {topic} and {level} placeholders. */
    public String explainTopic(String topic, String level) {
        PromptTemplate template = new PromptTemplate(
                "Explain {topic} to someone with {level} level knowledge. Keep it under 150 words.");
        Prompt prompt = template.create(Map.of("topic", topic, "level", level));
        return chatClient.prompt(prompt).call().content();
    }

    /** Custom system message overrides the default. */
    public String chatWithSystem(String systemPrompt, String userMessage) {
        return chatClient.prompt()
                .system(systemPrompt)
                .user(userMessage)
                .call()
                .content();
    }

    /** Streaming response as a Flux of String chunks. */
    public Flux<String> stream(String userMessage) {
        return chatClient.prompt()
                .user(userMessage)
                .stream()
                .content();
    }

    /** Multi-turn chat with memory — conversationId keeps history. */
    public String chatWithMemory(String conversationId, String userMessage) {
        return memoryChatClient.prompt()
                .user(userMessage)
                .advisors(a -> a.param(
                        org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor
                                .CHAT_MEMORY_CONVERSATION_ID_KEY,
                        conversationId))
                .call()
                .content();
    }

    /** Full ChatResponse — gives access to metadata, usage, etc. */
    public ChatResponse chatFull(String userMessage) {
        return chatClient.prompt()
                .user(userMessage)
                .call()
                .chatResponse();
    }
}
