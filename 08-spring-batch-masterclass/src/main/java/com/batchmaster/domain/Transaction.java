package com.batchmaster.domain;

import jakarta.persistence.*;
import jakarta.xml.bind.annotation.*;
import jakarta.xml.bind.annotation.adapters.XmlJavaTypeAdapter;
import com.batchmaster.util.LocalDateXmlAdapter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Transaction records.
 * Also annotated with JAXB for StaxEventItemReader (XML).
 * For JSON: Jackson with JavaTimeModule handles LocalDate deserialization.
 */
@Entity
@Table(name = "transactions", indexes = {
        @Index(name = "idx_txn_ref",        columnList = "referenceNumber", unique = true),
        @Index(name = "idx_txn_customer",   columnList = "customerId"),
        @Index(name = "idx_txn_status",     columnList = "status"),
        @Index(name = "idx_txn_date",       columnList = "transactionDate")
})
@XmlRootElement(name = "transaction")
@XmlAccessorType(XmlAccessType.FIELD)
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50, unique = true)
    private String referenceNumber;

    @Column
    private Long customerId;

    @Column(length = 100)
    private String customerName;

    @Column(length = 100)
    private String productSku;

    @Column(length = 100)
    private String productName;

    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(precision = 12, scale = 2)
    private BigDecimal taxAmount;

    @Column(precision = 12, scale = 2)
    private BigDecimal discountAmount;

    @Column(length = 10)
    private String currency;

    @Column(length = 50)
    private String status;       // PENDING, COMPLETED, FAILED, REFUNDED

    @Column(length = 50)
    private String paymentMethod;

    @Column
    @XmlJavaTypeAdapter(LocalDateXmlAdapter.class)
    private LocalDate transactionDate;

    @Column(length = 50)
    private String channel;     // ONLINE, IN_STORE, MOBILE

    @Column
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime updatedAt;

    @PrePersist  void prePersist() { createdAt = updatedAt = LocalDateTime.now(); }
    @PreUpdate   void preUpdate()  { updatedAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getProductSku() { return productSku; }
    public void setProductSku(String productSku) { this.productSku = productSku; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDate transactionDate) { this.transactionDate = transactionDate; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
