# 37 — Spring WebSocket Advanced

> **Full-duplex real-time communication** — STOMP over WebSocket, SockJS fallback, `@MessageMapping`/`@SendTo`/`@SendToUser`, Redis Pub/Sub for multi-instance broadcasting, `ChannelInterceptor` for auth and rate-limiting, raw `TextWebSocketHandler`, and `@ConnectEvent`/`@DisconnectEvent` lifecycle.

---

## What & Why

| Aspect | Detail |
|--------|--------|
| **Spring Boot** | 3.2.3 |
| **Java** | 21 |
| **Server port** | 8109 |
| **Dependencies** | `spring-boot-starter-websocket`, `spring-boot-starter-data-redis`, `spring-boot-starter-security` |
| **WebSocket endpoints** | `/ws` (raw), `/ws-sockjs` (SockJS fallback), `/raw-ws` (no STOMP) |
| **Why it matters** | HTTP is request-response; WebSocket enables server-initiated push — critical for chat, live dashboards, collaborative editing, real-time notifications |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [WebSocketConfig — STOMP Broker and Endpoints](#websocketconfig--stomp-broker-and-endpoints)
4. [ChatController — @MessageMapping and @SendTo](#chatcontroller--messagemapping-and-sendto)
5. [NotificationController — @SendToUser](#notificationcontroller--sendtouser)
6. [AuthChannelInterceptor — STOMP Authentication](#authchannelinterceptor--stomp-authentication)
7. [RateLimitChannelInterceptor — Token Bucket per Session](#ratelimitchannelinterceptor--token-bucket-per-session)
8. [Redis Pub/Sub — Horizontal Scaling](#redis-pubsub--horizontal-scaling)
9. [RawWebSocketHandler — No STOMP](#rawwebsockethandler--no-stomp)
10. [WebSocketEventListener — Lifecycle Events](#websocketeventlistener--lifecycle-events)
11. [Client Connection Guide](#client-connection-guide)
12. [Running with Docker](#running-with-docker)
13. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
┌───────────────────────────────────────────────────────────────────────────┐
│                      STOMP Message Flow                                    │
│                                                                             │
│  Browser A                    Spring Boot :8109         Browser B           │
│  ┌─────────┐  CONNECT         ┌─────────────────┐      ┌─────────┐        │
│  │  STOMP  │─────────────────▶│  /ws endpoint   │      │  STOMP  │        │
│  │  Client │                  │                 │      │  Client │        │
│  │         │  SUBSCRIBE       │  STOMP Broker   │◀─────│         │        │
│  │         │─────────────────▶│  /topic/chat/X  │      │         │        │
│  │         │  SEND /app/...   │  /queue/...     │      │         │        │
│  │         │─────────────────▶│                 │─────▶│         │        │
│  └─────────┘                  └────────┬────────┘      └─────────┘        │
│                                         │                                   │
│  ChannelInterceptors (inbound channel): │                                   │
│  1. AuthChannelInterceptor              │  SockJS fallback:                 │
│     - CONNECT: authenticate login/pass  │  /ws-sockjs (for proxies/IE)     │
│  2. RateLimitChannelInterceptor         │                                   │
│     - SEND: token bucket per session    │  Raw WS (no STOMP):               │
│                                         │  /raw-ws (TextWebSocketHandler)  │
└─────────────────────────────────────────┼───────────────────────────────────┘
                                          │
┌─────────────────────────────────────────▼───────────────────────────────────┐
│                    Redis Pub/Sub (Horizontal Scaling)                        │
│                                                                              │
│  Instance A                    Redis :6379              Instance B           │
│  ┌──────────┐  PUBLISH         ┌─────────────────┐     ┌──────────┐        │
│  │  Redis   │─────────────────▶│  chat:messages  │     │  Redis   │        │
│  │  Publisher│                 │  notifications  │────▶│  Subscriber│       │
│  └──────────┘                  └─────────────────┘     │  → STOMP │        │
│  (client on A sends message)                            │  forward │        │
│                                                         └──────────┘        │
│                                                    (client on B receives)   │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Project Structure

```
37-spring-websocket-advanced/
├── pom.xml
└── src/main/java/com/websocket/
    ├── SpringWebSocketAdvancedApplication.java
    ├── config/
    │   ├── WebSocketConfig.java           # @EnableWebSocketMessageBroker, STOMP broker
    │   ├── RedisConfig.java               # Redis pub/sub listener container
    │   ├── RawWebSocketConfig.java        # Register /raw-ws endpoint
    │   └── SecurityConfig.java            # Spring Security config
    ├── controller/
    │   ├── ChatController.java            # @MessageMapping, @SendTo, @SendToUser
    │   ├── NotificationController.java    # REST → STOMP push via SimpMessagingTemplate
    │   └── WebSocketEventListener.java    # @ConnectEvent/@DisconnectEvent
    ├── handler/
    │   └── RawWebSocketHandler.java       # Raw TextWebSocketHandler (no STOMP)
    ├── interceptor/
    │   └── RateLimitChannelInterceptor.java  # Token-bucket per STOMP session
    ├── security/
    │   └── AuthChannelInterceptor.java    # STOMP CONNECT authentication
    ├── service/
    │   ├── ChatService.java               # Message processing + Redis publish
    │   ├── NotificationService.java       # Create + push notifications
    │   ├── RedisMessagePublisher.java     # Publishes to Redis channels
    │   ├── RedisMessageSubscriber.java    # Receives from Redis, forwards to STOMP
    │   └── SessionRegistry.java          # Active session tracking
    └── model/
        ├── ChatMessage.java               # STOMP message payload
        ├── Notification.java              # Notification payload
        └── UserSession.java               # Session metadata
```

---

## WebSocketConfig — STOMP Broker and Endpoints

```java
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // ── In-memory simple broker ──────────────────────────────────────────
        registry.enableSimpleBroker("/topic", "/queue")
            .setHeartbeatValue(new long[]{10_000, 10_000})  // client↔server heartbeat 10s
            .setTaskScheduler(scheduler);

        // Client SEND messages must start with /app → @MessageMapping methods
        registry.setApplicationDestinationPrefixes("/app");

        // convertAndSendToUser("/user/{username}/queue/...") resolves to correct session
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Modern browsers: pure WebSocket upgrade
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");

        // Legacy browsers / corporate proxies: SockJS polyfill
        registry.addEndpoint("/ws-sockjs")
            .setAllowedOriginPatterns("*")
            .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        // Applied in order: auth first, then rate limiting
        registration.interceptors(authChannelInterceptor, rateLimitChannelInterceptor);
    }
}
```

### Destination Namespace

| Prefix | Direction | Purpose |
|--------|-----------|---------|
| `/app/...` | Client → Server | Routes to `@MessageMapping` methods |
| `/topic/...` | Server → All subscribers | Broadcast to a topic |
| `/queue/...` | Server → One user | User-specific message queue |
| `/user/queue/...` | Server → Specific user | Resolved by user destination prefix |

---

## ChatController — @MessageMapping and @SendTo

```java
@Controller
public class ChatController {

    // Client sends to: /app/chat.send/{room}
    // Server broadcasts to: (handled by ChatService → /topic/chat/{room})
    @MessageMapping("/chat.send/{room}")
    public void sendMessage(@DestinationVariable String room,
                            @Payload ChatMessage message,
                            Principal principal) {
        message.setSender(principal.getName());  // Principal injected by AuthChannelInterceptor
        message.setRoom(room);
        chatService.processMessage(message);     // → publishes to Redis → STOMP /topic/chat/{room}
    }

    // Client sends to: /app/chat.join/{room}
    // Server broadcasts return value to: /topic/chat/{room}
    @MessageMapping("/chat.join/{room}")
    @SendTo("/topic/chat/{room}")              // return value auto-broadcast
    public ChatMessage joinRoom(@DestinationVariable String room,
                                SimpMessageHeaderAccessor headerAccessor,
                                Principal principal) {
        headerAccessor.getSessionAttributes().put("username", principal.getName());
        headerAccessor.getSessionAttributes().put("room", room);
        return new ChatMessage(Type.JOIN, principal.getName() + " joined", principal.getName(), room);
    }

    // Private message — only the sender receives the reply
    @MessageMapping("/chat.private")
    @SendToUser("/queue/reply")               // delivered to: /user/{sender}/queue/reply
    public ChatMessage privateMessage(@Payload ChatMessage message, Principal principal) {
        message.setSender(principal.getName());
        return message;
    }

    // Error handler — sends exception to: /user/{session}/queue/errors
    @MessageExceptionHandler
    @SendToUser("/queue/errors")
    public ChatMessage handleException(Throwable ex) {
        return new ChatMessage(Type.ERROR, ex.getMessage(), "system", null);
    }
}
```

### Key STOMP Annotations

| Annotation | Purpose |
|-----------|---------|
| `@MessageMapping("/path")` | Maps STOMP SEND frames to a handler method (like `@RequestMapping` for WS) |
| `@SendTo("/topic/dest")` | Broadcasts method return value to a destination |
| `@SendToUser("/queue/dest")` | Sends to the connected user's personal queue |
| `@DestinationVariable` | Extracts path variable from destination (like `@PathVariable`) |
| `@Payload` | Binds STOMP message body (auto-deserialized from JSON) |
| `@MessageExceptionHandler` | Handles exceptions from `@MessageMapping` methods |

---

## NotificationController — @SendToUser

```java
@RestController  // REST endpoint that pushes to WebSocket
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final SimpMessagingTemplate messagingTemplate;

    // HTTP POST → push notification to a specific WebSocket user
    @PostMapping("/send/{username}")
    public ResponseEntity<Notification> sendToUser(
            @PathVariable String username,
            @RequestBody NotificationRequest request) {
        Notification notification = notificationService.create(request, username);

        // Sends to: /user/{username}/queue/notifications
        // Only the session where principal.getName() == username receives it
        messagingTemplate.convertAndSendToUser(
            username, "/queue/notifications", notification);

        return ResponseEntity.ok(notification);
    }

    // HTTP POST → broadcast to all subscribers of /topic/notifications
    @PostMapping("/broadcast")
    public ResponseEntity<Notification> broadcast(@RequestBody NotificationRequest request) {
        Notification notification = notificationService.create(request, null);
        messagingTemplate.convertAndSend("/topic/notifications", notification);
        return ResponseEntity.ok(notification);
    }
}
```

### `SimpMessagingTemplate` Methods

| Method | Destination | Recipients |
|--------|-------------|-----------|
| `convertAndSend("/topic/room")` | `/topic/room` | All subscribers |
| `convertAndSendToUser(username, "/queue/dest")` | `/user/{username}/queue/dest` | Single user's sessions |
| `convertAndSend("/queue/dest")` | `/queue/dest` | All subscribers to that queue |

---

## AuthChannelInterceptor — STOMP Authentication

```java
@Component
public class AuthChannelInterceptor implements ChannelInterceptor {

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
            MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            // Read credentials from STOMP CONNECT headers:
            // CONNECT
            // login:alice
            // passcode:password
            String login = accessor.getLogin();
            String passcode = accessor.getPasscode();

            Authentication auth = authenticate(login, passcode);
            if (auth != null) {
                accessor.setUser(auth);   // Principal now available in @MessageMapping
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        return message;
    }
}
```

**Flow:**
1. Client sends STOMP `CONNECT` frame with `login:` and `passcode:` headers
2. `AuthChannelInterceptor.preSend()` intercepts the `CONNECT` command
3. Validates credentials via `UserDetailsService`
4. Sets `Principal` on the STOMP session via `accessor.setUser(auth)`
5. All subsequent `@MessageMapping` methods receive the `Principal`

---

## RateLimitChannelInterceptor — Token Bucket per Session

```java
@Component
public class RateLimitChannelInterceptor implements ChannelInterceptor {

    static final int CAPACITY = 10;          // max burst: 10 messages
    static final long REFILL_RATE_MS = 1_000; // refill 1 token per second

    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = ...;

        if (!StompCommand.SEND.equals(accessor.getCommand())) {
            return message;  // only rate-limit SEND frames
        }

        String sessionId = accessor.getSessionId();
        TokenBucket bucket = buckets.computeIfAbsent(sessionId, id -> new TokenBucket(CAPACITY));

        if (!bucket.tryConsume()) {
            log.warn("Rate limit exceeded: session={}", sessionId);
            return null;     // drop message (return null = message rejected)
        }

        return message;
    }
}
```

**Token Bucket Algorithm:** Each session starts with 10 tokens. Each SEND consumes 1 token. Tokens refill at 1 per second. When bucket is empty, messages are dropped.

---

## Redis Pub/Sub — Horizontal Scaling

```
Without Redis (single instance):
  Client A → Instance 1 → STOMP broker → Client B (on Instance 1) ✅
  Client A → Instance 1 → STOMP broker → Client C (on Instance 2) ❌

With Redis Pub/Sub (multi-instance):
  Client A → Instance 1 → Redis publish → Instance 2 subscribes → Client C ✅
```

### Publisher (Instance receiving the message)

```java
@Service
public class RedisMessagePublisher {

    public void publishChatMessage(ChatMessage message) {
        String json = objectMapper.writeValueAsString(message);
        redisTemplate.convertAndSend("chat:messages", json);
        // All instances subscribed to "chat:messages" will receive this
    }

    public void publishNotification(Notification notification) {
        String json = objectMapper.writeValueAsString(notification);
        redisTemplate.convertAndSend("notifications", json);
    }
}
```

### Subscriber (All instances including the publisher)

```java
@Component
public class RedisMessageSubscriber {

    // Method name matches MessageListenerAdapter("onChatMessage")
    public void onChatMessage(String messageJson) {
        ChatMessage msg = objectMapper.readValue(messageJson, ChatMessage.class);
        // Forward to STOMP broker — reaches locally connected clients
        messagingTemplate.convertAndSend("/topic/chat/" + msg.getRoom(), msg);
    }

    public void onNotification(String notificationJson) {
        Notification notification = objectMapper.readValue(notificationJson, Notification.class);
        if (notification.getTargetUser() != null) {
            // User-specific push — only reaches this instance's connected sessions for that user
            messagingTemplate.convertAndSendToUser(
                notification.getTargetUser(), "/queue/notifications", notification);
        } else {
            messagingTemplate.convertAndSend("/topic/notifications", notification);
        }
    }
}
```

### Redis Listener Container

```java
@Bean
public RedisMessageListenerContainer redisMessageListenerContainer(...) {
    RedisMessageListenerContainer container = new RedisMessageListenerContainer();
    container.setConnectionFactory(factory);

    // Subscribe to chat:messages → call onChatMessage()
    container.addMessageListener(chatAdapter, new PatternTopic("chat:messages"));

    // Subscribe to notifications → call onNotification()
    container.addMessageListener(notifAdapter, new PatternTopic("notifications"));
    return container;
}
```

---

## RawWebSocketHandler — No STOMP

```java
@Component
public class RawWebSocketHandler extends TextWebSocketHandler {

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessionRegistry.register(new UserSession(session.getId(), username, ip));
        session.sendMessage(new TextMessage("Welcome! Session: " + session.getId()));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String payload = message.getPayload();
        sessionRegistry.touch(session.getId());

        if ("ping".equalsIgnoreCase(payload.trim())) {
            session.sendMessage(new TextMessage("pong"));  // heartbeat
            return;
        }

        // Echo back with sender prefix
        session.sendMessage(new TextMessage("[echo] " + payload));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessionRegistry.deregister(session.getId());
    }
}
```

Registered in `RawWebSocketConfig`:
```java
registry.addHandler(rawWebSocketHandler, "/raw-ws").setAllowedOrigins("*");
```

---

## WebSocketEventListener — Lifecycle Events

```java
@Component
public class WebSocketEventListener {

    // Fired when a STOMP CONNECT is established
    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        log.info("STOMP session connected: {}", sessionId);
    }

    // Fired when a STOMP session disconnects (also covers abnormal closes)
    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String username = (String) accessor.getSessionAttributes().get("username");
        String room     = (String) accessor.getSessionAttributes().get("room");
        if (username != null && room != null) {
            // Broadcast leave message to the room
            chatService.broadcastPresence(ChatMessage.Type.LEAVE, username, room);
        }
    }
}
```

---

## Client Connection Guide

### JavaScript STOMP Client (with SockJS)

```javascript
const socket = new SockJS('http://localhost:8109/ws-sockjs');
const stompClient = Stomp.over(socket);

// Connect with credentials (handled by AuthChannelInterceptor)
stompClient.connect(
  { login: 'user', passcode: 'password' },
  (frame) => {
    console.log('Connected:', frame);

    // Subscribe to a chat room
    stompClient.subscribe('/topic/chat/general', (message) => {
      const chatMsg = JSON.parse(message.body);
      console.log(chatMsg.sender, ':', chatMsg.content);
    });

    // Subscribe to personal notifications
    stompClient.subscribe('/user/queue/notifications', (message) => {
      console.log('Notification:', JSON.parse(message.body));
    });

    // Join the room
    stompClient.send('/app/chat.join/general', {}, JSON.stringify({}));

    // Send a chat message
    stompClient.send('/app/chat.send/general', {}, JSON.stringify({
      content: 'Hello everyone!'
    }));
  }
);
```

### Raw WebSocket (no STOMP)

```javascript
const ws = new WebSocket('ws://localhost:8109/raw-ws');
ws.onmessage = (e) => console.log('Received:', e.data);
ws.send('Hello');
ws.send('ping'); // → "pong"
```

---

## Running with Docker

```bash
# Start Redis
docker run -d --name redis -p 6379:6379 redis:7-alpine

# Start the application
cd 37-spring-websocket-advanced
mvn spring-boot:run
# Credentials: user / password (from application.yml)
```

---

## Key Learning Points

| # | Concept | Takeaway |
|---|---------|----------|
| 1 | **`@EnableWebSocketMessageBroker`** | Turns the app into a STOMP message broker; activates `@MessageMapping` handler scanning |
| 2 | **Simple broker vs RabbitMQ broker** | Simple broker is in-memory (single instance); for production multi-instance use `enableStompBrokerRelay()` pointing to RabbitMQ |
| 3 | **`/app` prefix routing** | Client sends to `/app/chat.send` → routes to `@MessageMapping("/chat.send")`; without `/app` → goes directly to broker |
| 4 | **`@SendTo` vs `@SendToUser`** | `@SendTo("/topic/x")` — broadcast to all; `@SendToUser("/queue/x")` — only to the `Principal`'s session(s) |
| 5 | **`@DestinationVariable`** | Extracts dynamic path segments from STOMP destination; maps like `@PathVariable` in REST |
| 6 | **SockJS fallback** | When WebSocket is blocked (proxy, firewall, IE), SockJS falls back to long-polling or Server-Sent Events transparently |
| 7 | **`ChannelInterceptor`** | Intercepts STOMP frames before dispatch; two interceptors chained: `AuthChannelInterceptor` then `RateLimitChannelInterceptor` |
| 8 | **STOMP auth pattern** | `CONNECT` frame carries `login`/`passcode` headers; interceptor validates and calls `accessor.setUser()` — `Principal` available in all handlers |
| 9 | **Return `null` from interceptor** | Returning `null` from `preSend()` silently drops the message — used for rate limiting and authorization |
| 10 | **Redis Pub/Sub for scaling** | Each instance publishes received messages to Redis; all instances subscribe and forward to their local STOMP broker — enables multi-instance deployments |
| 11 | **`SimpMessagingTemplate`** | Spring's high-level STOMP push API; use in REST controllers or services to push messages to WebSocket clients |
| 12 | **`SessionConnectedEvent` / `SessionDisconnectEvent`** | Spring application events fired on STOMP connect/disconnect — ideal for presence tracking, room cleanup |
| 13 | **Raw `TextWebSocketHandler`** | When STOMP overhead is unwanted (binary streaming, custom protocols), use `TextWebSocketHandler` directly |
| 14 | **Heartbeat** | `setHeartbeatValue(new long[]{10_000, 10_000})` enables client-server keepalive pings every 10 seconds — prevents silent connection drops |
