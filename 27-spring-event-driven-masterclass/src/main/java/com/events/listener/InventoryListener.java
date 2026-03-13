package com.events.listener;

import com.events.event.LowStockEvent;
import com.events.event.OrderCancelledEvent;
import com.events.event.OrderCreatedEvent;
import com.events.model.AuditLog;
import com.events.repository.AuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * InventoryListener — synchronous listener with @Order(2).
 *
 * Demonstrates event chaining: after reserving stock for an order,
 * if stock falls below threshold a new {@link LowStockEvent} is published.
 * That secondary event is handled by the same or different listeners.
 *
 * Key insight: publishing an event inside a listener runs all listeners
 * for that second event BEFORE continuing in this listener (depth-first).
 */
@Component
@Order(2)
public class InventoryListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryListener.class);

    // Simulated in-memory stock (product → quantity)
    private static final java.util.concurrent.ConcurrentHashMap<String, Integer> STOCK =
            new java.util.concurrent.ConcurrentHashMap<>();
    static {
        STOCK.put("Laptop", 10);
        STOCK.put("Mouse", 50);
        STOCK.put("Keyboard", 25);
    }
    private static final int LOW_STOCK_THRESHOLD = 5;

    private final ApplicationEventPublisher eventPublisher;
    private final AuditLogRepository auditLogRepository;

    public InventoryListener(ApplicationEventPublisher eventPublisher,
                              AuditLogRepository auditLogRepository) {
        this.eventPublisher = eventPublisher;
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * Reserve stock when an order is created.
     * Chains {@link LowStockEvent} if remaining stock drops below threshold.
     */
    @EventListener
    public void onOrderCreated(OrderCreatedEvent event) {
        String product = event.getOrder().getProductName();
        int qty = event.getOrder().getQuantity();

        int remaining = STOCK.merge(product, -qty, Integer::sum);
        log.info("[INVENTORY] Reserved {} x {} — remaining: {}", qty, product, remaining);

        auditLogRepository.save(new AuditLog("InventoryReserved",
                "Reserved " + qty + " units of " + product));

        if (remaining < LOW_STOCK_THRESHOLD) {
            log.warn("[INVENTORY] Low stock for {} (remaining={})", product, remaining);
            // Publish a secondary event — all listeners for LowStockEvent run now
            eventPublisher.publishEvent(new LowStockEvent(product, remaining, LOW_STOCK_THRESHOLD));
        }
    }

    /**
     * Release stock when an order is cancelled.
     */
    @EventListener
    public void onOrderCancelled(OrderCancelledEvent event) {
        String product = event.getOrder().getProductName();
        int qty = event.getOrder().getQuantity();

        STOCK.merge(product, qty, Integer::sum);
        log.info("[INVENTORY] Released {} x {} (order #{})", qty, product, event.getOrder().getId());

        auditLogRepository.save(new AuditLog("InventoryReleased",
                "Released " + qty + " units of " + product));
    }

    /**
     * React to the secondary LowStockEvent (event chaining).
     */
    @EventListener
    public void onLowStock(LowStockEvent event) {
        log.warn("[INVENTORY] ALERT — low stock: product={}, remaining={}",
                event.getProductName(), event.getRemainingStock());
        auditLogRepository.save(new AuditLog("LowStockAlert",
                "Low stock alert for " + event.getProductName()
                        + ": remaining=" + event.getRemainingStock()));
    }

    // Package-visible for tests
    static java.util.Map<String, Integer> getStock() { return STOCK; }

    static void resetStock() {
        STOCK.put("Laptop", 10);
        STOCK.put("Mouse", 50);
        STOCK.put("Keyboard", 25);
    }
}
