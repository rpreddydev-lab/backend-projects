package com.streaming.masterclass;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Boot Streaming Masterclass
 *
 * Covers:
 *  - Server-Sent Events (SSE) via WebFlux
 *  - Reactive REST with WebFlux (Flux / Mono)
 *  - WebSocket (text + binary)
 *  - RSocket (request-response, request-stream, fire-and-forget, channel)
 *  - R2DBC (reactive relational database access)
 *  - Reactor Sinks (hot publishers / multicast)
 *  - Backpressure strategies
 *  - Reactive Security
 */
@SpringBootApplication
@EnableScheduling
public class StreamingMasterApplication {
    public static void main(String[] args) {
        SpringApplication.run(StreamingMasterApplication.class, args);
    }
}
