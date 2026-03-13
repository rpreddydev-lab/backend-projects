package com.ai;

import com.ai.chat.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.InMemoryChatMemory;
import com.ai.mock.TestChatModel;
import org.springframework.ai.chat.model.ChatResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ChatService tests using MockChatModel — no real API calls.
 *
 * MockChatModel returns predefined responses, letting us test
 * prompt assembly, service logic, and response mapping without OpenAI.
 */
class ChatServiceTest {

    private static final String MOCK_RESPONSE = "This is a mock AI response.";

    private ChatService buildService(String fixedResponse) {
        TestChatModel mockModel = new TestChatModel(fixedResponse);
        ChatClient chatClient = ChatClient.builder(mockModel).build();
        ChatClient memoryClient = ChatClient.builder(mockModel)
                .defaultAdvisors(new org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor(
                        new InMemoryChatMemory()))
                .build();
        return new ChatService(chatClient, memoryClient);
    }

    @Test
    void chat_returnsModelResponse() {
        ChatService service = buildService(MOCK_RESPONSE);
        String result = service.chat("Hello");
        assertThat(result).isEqualTo(MOCK_RESPONSE);
    }

    @Test
    void explainTopic_returnsMockedContent() {
        ChatService service = buildService("Java is an object-oriented language.");
        String result = service.explainTopic("Java", "beginner");
        assertThat(result).isNotBlank();
        assertThat(result).isEqualTo("Java is an object-oriented language.");
    }

    @Test
    void chatWithSystem_returnsResponse() {
        ChatService service = buildService("System override response.");
        String result = service.chatWithSystem("You are a pirate.", "Say hello");
        assertThat(result).isEqualTo("System override response.");
    }

    @Test
    void stream_returnsFlux() {
        ChatService service = buildService("Streamed chunk");
        var flux = service.stream("Tell me a story");
        assertThat(flux).isNotNull();
        String joined = flux.collectList().block().stream()
                .reduce("", String::concat);
        assertThat(joined).isNotBlank();
    }

    @Test
    void chatWithMemory_returnsResponse() {
        ChatService service = buildService("Memory response.");
        String r1 = service.chatWithMemory("conv1", "My name is Alice");
        String r2 = service.chatWithMemory("conv1", "What is my name?");
        assertThat(r1).isNotBlank();
        assertThat(r2).isNotBlank();
    }

    @Test
    void chatFull_returnsChatResponse() {
        ChatService service = buildService("Full response.");
        ChatResponse response = service.chatFull("What is 2+2?");
        assertThat(response).isNotNull();
        assertThat(response.getResult().getOutput().getText()).isEqualTo("Full response.");
    }
}
