package com.jpa.masterclass.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * LESSON: SINGLE_TABLE Inheritance Strategy.
 * All subclasses share ONE table "payments".
 * @DiscriminatorColumn defines the type column ("payment_type").
 * PROS: best performance (no JOINs), simple schema.
 * CONS: subclass-specific columns must be nullable at DB level.
 */
@Entity
@Table(name = "payments")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "payment_type", discriminatorType = DiscriminatorType.STRING)
public abstract class Payment {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, precision = 10, scale = 2) private BigDecimal amount;
    @Column(nullable = false) private LocalDateTime paymentDate;
    @Enumerated(EnumType.STRING) private PaymentStatus status;

    public Payment() {}
    public Payment(Long id, BigDecimal amount, LocalDateTime paymentDate, PaymentStatus status) {
        this.id=id; this.amount=amount; this.paymentDate=paymentDate; this.status=status;
    }

    public Long getId(){return id;} public void setId(Long v){id=v;}
    public BigDecimal getAmount(){return amount;} public void setAmount(BigDecimal v){amount=v;}
    public LocalDateTime getPaymentDate(){return paymentDate;} public void setPaymentDate(LocalDateTime v){paymentDate=v;}
    public PaymentStatus getStatus(){return status;} public void setStatus(PaymentStatus v){status=v;}

    @Override public String toString(){return "Payment{id="+id+", amount="+amount+", status="+status+"}";}
}
