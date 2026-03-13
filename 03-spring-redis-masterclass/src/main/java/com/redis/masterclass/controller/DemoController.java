package com.redis.masterclass.controller;

import com.redis.masterclass.dto.ApiResponse;
import com.redis.masterclass.metrics.RedisMetricsService;
import com.redis.masterclass.model.RedisEvent;
import com.redis.masterclass.pipeline.PipelineService;
import com.redis.masterclass.pubsub.EventPublisher;
import com.redis.masterclass.pubsub.EventSubscriber;
import com.redis.masterclass.service.CounterService;
import com.redis.masterclass.service.HyperLogLogService;
import com.redis.masterclass.service.OnlineUsersService;
import com.redis.masterclass.service.TransactionService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * DemoController — Miscellaneous Redis feature demos
 *
 * Covers:
 *   - HyperLogLog (unique visitor counting)
 *   - Pub/Sub (publish event + view received events)
 *   - Transactions (MULTI/EXEC credit transfer)
 *   - Pipeline (bulk counters)
 *   - Atomic counters (INCR)
 *   - Set operations (online users)
 *   - Spring Session (HTTP session stored in Redis)
 *   - Metrics summary
 */
@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final HyperLogLogService hllService;
    private final EventPublisher eventPublisher;
    private final EventSubscriber eventSubscriber;
    private final TransactionService transactionService;
    private final PipelineService pipelineService;
    private final CounterService counterService;
    private final OnlineUsersService onlineUsersService;
    private final RedisMetricsService metricsService;

    public DemoController(HyperLogLogService hllService,
                           EventPublisher eventPublisher,
                           EventSubscriber eventSubscriber,
                           TransactionService transactionService,
                           PipelineService pipelineService,
                           CounterService counterService,
                           OnlineUsersService onlineUsersService,
                           RedisMetricsService metricsService) {
        this.hllService         = hllService;
        this.eventPublisher     = eventPublisher;
        this.eventSubscriber    = eventSubscriber;
        this.transactionService = transactionService;
        this.pipelineService    = pipelineService;
        this.counterService     = counterService;
        this.onlineUsersService = onlineUsersService;
        this.metricsService     = metricsService;
    }

    // ──────────────────────────────────────────
    // HyperLogLog
    // ──────────────────────────────────────────

    @PostMapping("/hll/visit")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recordVisit(
            @RequestParam(defaultValue = "anonymous") String userId) {
        String today = LocalDate.now().toString();
        boolean isNew = hllService.recordPageView(today, userId);
        long count    = hllService.countUniqueVisitors(today);
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "date", today, "userId", userId,
                "newUniqueVisitor", isNew, "uniqueVisitorsToday", count)));
    }

    @GetMapping("/hll/unique-visitors")
    public ResponseEntity<ApiResponse<Map<String, Object>>> uniqueVisitors(
            @RequestParam(defaultValue = "0") int daysBack) {
        String date = LocalDate.now().minusDays(daysBack).toString();
        long count  = hllService.countUniqueVisitors(date);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("date", date, "uniqueVisitors", count)));
    }

    // ──────────────────────────────────────────
    // Pub/Sub
    // ──────────────────────────────────────────

    @PostMapping("/pubsub/publish")
    public ResponseEntity<ApiResponse<String>> publishEvent(
            @RequestParam(defaultValue = "SYSTEM_ALERT") String eventType,
            @RequestParam(defaultValue = "test-payload") String payload) {
        RedisEvent event = new RedisEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setType(RedisEvent.EventType.valueOf(eventType));
        event.setPayload(payload);
        event.setSource("demo-controller");
        event.setOccurredAt(java.time.LocalDateTime.now());

        eventPublisher.publish(event);
        metricsService.recordPublish();
        return ResponseEntity.ok(ApiResponse.ok("Event published to " + eventPublisher.getChannel(), event.getEventId()));
    }

    @GetMapping("/pubsub/received")
    public ResponseEntity<ApiResponse<List<String>>> getReceivedEvents() {
        return ResponseEntity.ok(ApiResponse.ok(eventSubscriber.getRecentEvents()));
    }

    // ──────────────────────────────────────────
    // Transactions (MULTI/EXEC)
    // ──────────────────────────────────────────

    @PostMapping("/transaction/transfer")
    public ResponseEntity<ApiResponse<String>> transfer(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam long amount) {
        List<Object> results = transactionService.transferCredits(from, to, amount);
        return ResponseEntity.ok(ApiResponse.ok("Transfer executed (MULTI/EXEC)", results.toString()));
    }

    @PostMapping("/transaction/init-counter")
    public ResponseEntity<ApiResponse<String>> initCounter(
            @RequestParam String key,
            @RequestParam(defaultValue = "0") long initialValue,
            @RequestParam(defaultValue = "3600") long ttlSeconds) {
        List<Object> results = transactionService.initCounterIfAbsent(key, initialValue, Duration.ofSeconds(ttlSeconds));
        return ResponseEntity.ok(ApiResponse.ok("Counter initialized (MULTI/EXEC)", results.toString()));
    }

    // ──────────────────────────────────────────
    // Pipeline
    // ──────────────────────────────────────────

    @PostMapping("/pipeline/bulk-increments")
    public ResponseEntity<ApiResponse<List<Object>>> bulkIncrements(
            @RequestBody List<String> keys) {
        List<Object> results = pipelineService.bulkIncrements(keys);
        return ResponseEntity.ok(ApiResponse.ok("Bulk INCR via pipeline", results));
    }

    // ──────────────────────────────────────────
    // Counters
    // ──────────────────────────────────────────

    @PostMapping("/counter/increment")
    public ResponseEntity<ApiResponse<Long>> increment(@RequestParam String key) {
        long value = counterService.increment(key);
        return ResponseEntity.ok(ApiResponse.ok(value));
    }

    @GetMapping("/counter/{key}")
    public ResponseEntity<ApiResponse<Long>> getCounter(@PathVariable String key) {
        long value = counterService.get(key).orElse(0L);
        return ResponseEntity.ok(ApiResponse.ok(value));
    }

    @GetMapping("/counter/views/{productId}")
    public ResponseEntity<ApiResponse<Long>> productViews(@PathVariable String productId) {
        long views = counterService.getProductViews(productId);
        return ResponseEntity.ok(ApiResponse.ok(views));
    }

    @PostMapping("/counter/views/{productId}")
    public ResponseEntity<ApiResponse<Long>> trackProductView(@PathVariable String productId) {
        long views = counterService.incrementProductViews(productId);
        return ResponseEntity.ok(ApiResponse.ok(views));
    }

    // ──────────────────────────────────────────
    // Online Users (Set operations)
    // ──────────────────────────────────────────

    @PostMapping("/users/online")
    public ResponseEntity<ApiResponse<Map<String, Object>>> goOnline(
            @RequestParam String userId) {
        boolean isNew = onlineUsersService.userOnline(userId);
        long count    = onlineUsersService.onlineCount();
        metricsService.updateOnlineUserCount(count);
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "userId", userId, "wasAlreadyOnline", !isNew, "totalOnline", count)));
    }

    @PostMapping("/users/offline")
    public ResponseEntity<ApiResponse<Long>> goOffline(@RequestParam String userId) {
        onlineUsersService.userOffline(userId);
        long count = onlineUsersService.onlineCount();
        metricsService.updateOnlineUserCount(count);
        return ResponseEntity.ok(ApiResponse.ok(count));
    }

    @GetMapping("/users/online/count")
    public ResponseEntity<ApiResponse<Long>> onlineCount() {
        return ResponseEntity.ok(ApiResponse.ok(onlineUsersService.onlineCount()));
    }

    // ──────────────────────────────────────────
    // Spring Session
    // ──────────────────────────────────────────

    @PostMapping("/session/set")
    public ResponseEntity<ApiResponse<String>> setSessionAttr(
            @RequestParam String key,
            @RequestParam String value,
            HttpSession session) {
        session.setAttribute(key, value);
        return ResponseEntity.ok(ApiResponse.ok(
                "Set session[" + key + "]=" + value + " | sessionId=" + session.getId(), "ok"));
    }

    @GetMapping("/session/get")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSession(HttpSession session) {
        java.util.Enumeration<String> attrNames = session.getAttributeNames();
        java.util.Map<String, Object> attrs = new java.util.LinkedHashMap<>();
        while (attrNames.hasMoreElements()) {
            String name = attrNames.nextElement();
            attrs.put(name, session.getAttribute(name));
        }
        attrs.put("_sessionId", session.getId());
        attrs.put("_maxInactiveInterval", session.getMaxInactiveInterval());
        return ResponseEntity.ok(ApiResponse.ok(attrs));
    }

    @DeleteMapping("/session")
    public ResponseEntity<ApiResponse<String>> invalidateSession(HttpSession session) {
        String id = session.getId();
        session.invalidate();
        return ResponseEntity.ok(ApiResponse.ok("Session invalidated: " + id, "ok"));
    }

    // ──────────────────────────────────────────
    // Metrics summary
    // ──────────────────────────────────────────

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> metricsSnapshot() {
        Map<String, Object> snapshot = Map.of(
                "cacheHitRatio",        metricsService.getCacheHitRatio(),
                "connectedClients",     metricsService.getConnectedClients(),
                "memoryUsedBytes",      metricsService.getMemoryUsedBytes(),
                "onlineUsers",          onlineUsersService.onlineCount()
        );
        return ResponseEntity.ok(ApiResponse.ok(snapshot));
    }
}
