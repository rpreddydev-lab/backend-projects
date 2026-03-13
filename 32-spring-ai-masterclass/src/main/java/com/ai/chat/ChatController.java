package com.ai.chat;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /** POST /api/chat  body: { "message": "..." } */
    @PostMapping
    public Map<String, String> chat(@RequestBody Map<String, String> body) {
        String response = chatService.chat(body.get("message"));
        return Map.of("response", response);
    }

    /** POST /api/chat/explain  body: { "topic": "...", "level": "beginner" } */
    @PostMapping("/explain")
    public Map<String, String> explain(@RequestBody Map<String, String> body) {
        String response = chatService.explainTopic(
                body.getOrDefault("topic", "Java"),
                body.getOrDefault("level", "beginner"));
        return Map.of("response", response);
    }

    /** POST /api/chat/system  body: { "system": "...", "message": "..." } */
    @PostMapping("/system")
    public Map<String, String> withSystem(@RequestBody Map<String, String> body) {
        String response = chatService.chatWithSystem(
                body.get("system"), body.get("message"));
        return Map.of("response", response);
    }

    /** GET /api/chat/stream?message=...  SSE streaming */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> stream(@RequestParam String message) {
        return chatService.stream(message);
    }

    /** POST /api/chat/memory  body: { "conversationId": "...", "message": "..." } */
    @PostMapping("/memory")
    public Map<String, String> withMemory(@RequestBody Map<String, String> body) {
        String response = chatService.chatWithMemory(
                body.getOrDefault("conversationId", "default"),
                body.get("message"));
        return Map.of("response", response);
    }
}
