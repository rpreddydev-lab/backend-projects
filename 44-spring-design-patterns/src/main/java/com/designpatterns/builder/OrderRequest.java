package com.designpatterns.builder;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Builder pattern — complex Order object constructed step-by-step.
 * Uses a hand-crafted builder (not Lombok) to demonstrate the pattern clearly.
 */
public class OrderRequest {

    private final String orderId;
    private final String customerId;
    private final List<String> items;
    private final BigDecimal totalAmount;
    private final String currency;
    private final String deliveryAddress;
    private final LocalDate deliveryDate;
    private final boolean express;
    private final String couponCode;

    private OrderRequest(Builder builder) {
        this.orderId         = builder.orderId;
        this.customerId      = builder.customerId;
        this.items           = Collections.unmodifiableList(new ArrayList<>(builder.items));
        this.totalAmount     = builder.totalAmount;
        this.currency        = builder.currency;
        this.deliveryAddress = builder.deliveryAddress;
        this.deliveryDate    = builder.deliveryDate;
        this.express         = builder.express;
        this.couponCode      = builder.couponCode;
    }

    public String getOrderId()         { return orderId; }
    public String getCustomerId()      { return customerId; }
    public List<String> getItems()     { return items; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getCurrency()        { return currency; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public LocalDate getDeliveryDate() { return deliveryDate; }
    public boolean isExpress()         { return express; }
    public String getCouponCode()      { return couponCode; }

    @Override
    public String toString() {
        return "OrderRequest{orderId='%s', customerId='%s', items=%s, total=%s %s, express=%s}"
                .formatted(orderId, customerId, items, totalAmount, currency, express);
    }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private String orderId = "ORD-" + System.nanoTime();
        private String customerId;
        private final List<String> items = new ArrayList<>();
        private BigDecimal totalAmount = BigDecimal.ZERO;
        private String currency = "USD";
        private String deliveryAddress;
        private LocalDate deliveryDate = LocalDate.now().plusDays(5);
        private boolean express = false;
        private String couponCode;

        public Builder customerId(String customerId)           { this.customerId = customerId; return this; }
        public Builder addItem(String item)                    { this.items.add(item); return this; }
        public Builder totalAmount(BigDecimal amount)          { this.totalAmount = amount; return this; }
        public Builder currency(String currency)               { this.currency = currency; return this; }
        public Builder deliveryAddress(String address)         { this.deliveryAddress = address; return this; }
        public Builder deliveryDate(LocalDate date)            { this.deliveryDate = date; return this; }
        public Builder express()                               { this.express = true; return this; }
        public Builder couponCode(String code)                 { this.couponCode = code; return this; }

        public OrderRequest build() {
            if (customerId == null) throw new IllegalStateException("customerId is required");
            if (items.isEmpty()) throw new IllegalStateException("At least one item is required");
            return new OrderRequest(this);
        }
    }
}
