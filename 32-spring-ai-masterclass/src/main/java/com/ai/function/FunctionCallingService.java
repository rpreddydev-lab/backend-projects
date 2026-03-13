package com.ai.function;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

/**
 * FunctionCallingService — demonstrates how to let the LLM call registered functions.
 *
 * When the user asks a question that requires external data (e.g., weather),
 * the model emits a function-call request, Spring AI invokes the bean,
 * and feeds the result back — transparently, in a single call().
 */
@Service
public class FunctionCallingService {

    private final ChatClient chatClient;

    public FunctionCallingService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /**
     * Allows the model to call the "currentWeather" function if needed.
     * The function name must match the @Bean name in FunctionConfig.
     */
    public String askWithWeatherTool(String userQuestion) {
        return chatClient.prompt()
                .user(userQuestion)
                .functions("currentWeather")
                .call()
                .content();
    }

    /** Ask a question with multiple tools available. */
    public String askWithAllTools(String userQuestion) {
        return chatClient.prompt()
                .user(userQuestion)
                .functions("currentWeather")
                .call()
                .content();
    }
}
