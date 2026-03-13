package com.cloud.masterclass.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Order — the central domain entity for this masterclass.
 *
 * <p>This entity is persisted to PostgreSQL (AWS RDS in production) via JPA.
 * It is also the payload for:
 * <ul>
 *   <li>Kafka events on the {@code orders} topic (MSK)</li>
 *   <li>SQS messages for async processing</li>
 *   <li>SNS notifications on status changes</li>
 *   <li>S3 document attachments (invoices, reports)</li>
 * </ul>
 *
 * <p><strong>No Lombok</strong> — JDK 25 annotation processor incompatibility.
 * Uses plain Java with inner Builder for clean construction.
 */
@Entity
@Table(
    name = "orders",
    indexes = {
        @Index(name = "idx_orders_customer_id", columnList = "customerId"),
        @Index(name = "idx_orders_status", columnList = "status"),
        @Index(name = "idx_orders_created_at", columnList = "createdAt")
    }
)
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** External order reference — UUID from the client */
    @Column(nullable = false, unique = true, length = 36)
    private String orderReference;

    /** Customer who placed the order */
    @Column(nullable = false, length = 100)
    private String customerId;

    @Column(nullable = false, length = 100)
    private String customerEmail;

    /** Product being ordered */
    @Column(nullable = false, length = 100)
    private String productName;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    /** S3 key where the invoice PDF is stored */
    @Column(name = "invoice_s3_key", length = 500)
    private String invoiceS3Key;

    /** Current lifecycle state */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    /** Kafka offset of the event that last updated this order */
    private Long kafkaOffset;

    /** SQS message ID that triggered processing */
    @Column(length = 36)
    private String sqsMessageId;

    // ---------------------------------------------------------------
    // JPA lifecycle hooks
    // ---------------------------------------------------------------

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = OrderStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // ---------------------------------------------------------------
    // Constructors
    // ---------------------------------------------------------------

    protected Order() {}

    private Order(Builder b) {
        this.orderReference  = b.orderReference;
        this.customerId      = b.customerId;
        this.customerEmail   = b.customerEmail;
        this.productName     = b.productName;
        this.quantity        = b.quantity;
        this.unitPrice       = b.unitPrice;
        this.totalAmount     = b.totalAmount;
        this.invoiceS3Key    = b.invoiceS3Key;
        this.status          = b.status;
        this.kafkaOffset     = b.kafkaOffset;
        this.sqsMessageId    = b.sqsMessageId;
    }

    // ---------------------------------------------------------------
    // Builder
    // ---------------------------------------------------------------

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private String orderReference;
        private String customerId;
        private String customerEmail;
        private String productName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalAmount;
        private String invoiceS3Key;
        private OrderStatus status = OrderStatus.PENDING;
        private Long kafkaOffset;
        private String sqsMessageId;

        public Builder orderReference(String v)  { this.orderReference = v; return this; }
        public Builder customerId(String v)       { this.customerId = v; return this; }
        public Builder customerEmail(String v)    { this.customerEmail = v; return this; }
        public Builder productName(String v)      { this.productName = v; return this; }
        public Builder quantity(Integer v)        { this.quantity = v; return this; }
        public Builder unitPrice(BigDecimal v)    { this.unitPrice = v; return this; }
        public Builder totalAmount(BigDecimal v)  { this.totalAmount = v; return this; }
        public Builder invoiceS3Key(String v)     { this.invoiceS3Key = v; return this; }
        public Builder status(OrderStatus v)      { this.status = v; return this; }
        public Builder kafkaOffset(Long v)        { this.kafkaOffset = v; return this; }
        public Builder sqsMessageId(String v)     { this.sqsMessageId = v; return this; }
        public Order build()                      { return new Order(this); }
    }

    // ---------------------------------------------------------------
    // Getters & Setters
    // ---------------------------------------------------------------

    public Long getId()                     { return id; }
    public String getOrderReference()       { return orderReference; }
    public String getCustomerId()           { return customerId; }
    public String getCustomerEmail()        { return customerEmail; }
    public String getProductName()          { return productName; }
    public Integer getQuantity()            { return quantity; }
    public BigDecimal getUnitPrice()        { return unitPrice; }
    public BigDecimal getTotalAmount()      { return totalAmount; }
    public String getInvoiceS3Key()         { return invoiceS3Key; }
    public OrderStatus getStatus()          { return status; }
    public Instant getCreatedAt()           { return createdAt; }
    public Instant getUpdatedAt()           { return updatedAt; }
    public Long getKafkaOffset()            { return kafkaOffset; }
    public String getSqsMessageId()         { return sqsMessageId; }

    public void setStatus(OrderStatus status)           { this.status = status; }
    public void setInvoiceS3Key(String invoiceS3Key)    { this.invoiceS3Key = invoiceS3Key; }
    public void setKafkaOffset(Long kafkaOffset)        { this.kafkaOffset = kafkaOffset; }
    public void setSqsMessageId(String sqsMessageId)    { this.sqsMessageId = sqsMessageId; }

    @Override
    public String toString() {
        return "Order{id=" + id + ", ref='" + orderReference + "', status=" + status + "}";
    }
}
