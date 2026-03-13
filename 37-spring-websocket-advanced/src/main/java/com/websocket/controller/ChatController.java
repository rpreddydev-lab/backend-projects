package com.websocket.controller;

import com.websocket.model.ChatMessage;
import com.websocket.service.ChatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/**
 * STOMP controller for chat room operations.
 *
 * <p>Client destinations (after {@code /app} prefix):
 * <ul>
 *   <li>{@code /chat.send/{room}} — send a chat message to a room</li>
 *   <li>{@code /chat.join/{room}} — join a room</li>
 *   <li>{@code /chat.leave/{room}} — leave a room</li>
 *   <li>{@code /chat.private} — send a private message to another user</li>
 * </ul>
 */
@Controller
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /**
     * Send a chat message to a room. Broadcasts to {@code /topic/chat/{room}}.
     */
    @MessageMapping("/chat.send/{room}")
    public void sendMessage(@DestinationVariable String room,
                            @Payload ChatMessage message,
                            Principal principal) {
        if (principal != null) {
            message.setSender(principal.getName());
        }
        message.setRoom(room);
        message.setType(ChatMessage.Type.CHAT);
        chatService.processMessage(message);
    }

    /**
     * Join a room — broadcasts a presence notification to the room topic.
     */
    @MessageMapping("/chat.join/{room}")
    @SendTo("/topic/chat/{room}")
    public ChatMessage joinRoom(@DestinationVariable String room,
                                SimpMessageHeaderAccessor headerAccessor,
                                Principal principal) {
        String username = principal != null ? principal.getName() : "anonymous";
        headerAccessor.getSessionAttributes().put("username", username);
        headerAccessor.getSessionAttributes().put("room", room);
        chatService.broadcastPresence(ChatMessage.Type.JOIN, username, room);
        log.info("User {} joined room {}", username, room);
        return new ChatMessage(ChatMessage.Type.JOIN, username + " joined the room", username, room);
    }

    /**
     * Leave a room.
     */
    @MessageMapping("/chat.leave/{room}")
    @SendTo("/topic/chat/{room}")
    public ChatMessage leaveRoom(@DestinationVariable String room, Principal principal) {
        String username = principal != null ? principal.getName() : "anonymous";
        chatService.broadcastPresence(ChatMessage.Type.LEAVE, username, room);
        log.info("User {} left room {}", username, room);
        return new ChatMessage(ChatMessage.Type.LEAVE, username + " left the room", username, room);
    }

    /**
     * Private message: delivered only to the sender's user queue.
     * The sender sees it echoed; a separate mechanism would route to the target user.
     */
    @MessageMapping("/chat.private")
    @SendToUser("/queue/reply")
    public ChatMessage privateMessage(@Payload ChatMessage message, Principal principal) {
        if (principal != null) {
            message.setSender(principal.getName());
        }
        message.setType(ChatMessage.Type.CHAT);
        return message;
    }

    // ── Error handling ────────────────────────────────────────────────────

    @MessageExceptionHandler
    @SendToUser("/queue/errors")
    public ChatMessage handleException(Throwable exception) {
        log.error("WebSocket message handling error: {}", exception.getMessage());
        return new ChatMessage(ChatMessage.Type.ERROR, exception.getMessage(), "system", null);
    }
}
