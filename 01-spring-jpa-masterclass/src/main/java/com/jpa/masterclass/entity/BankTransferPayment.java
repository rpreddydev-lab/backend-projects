package com.jpa.masterclass.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * LESSON: SINGLE_TABLE subclass 2.
 * @DiscriminatorValue("BANK_TRANSFER") stored in "payment_type" column.
 */
@Entity
@DiscriminatorValue("BANK_TRANSFER")
public class BankTransferPayment extends Payment {

    private String bankName;
    private String accountLastFour;
    private String routingNumber;

    public BankTransferPayment() {}

    public static Builder builder() { return new Builder(); }
    public static final class Builder {
        private Long id; private BigDecimal amount; private LocalDateTime paymentDate;
        private PaymentStatus status;
        private String bankName, accountLastFour, routingNumber;
        public Builder id(Long v){id=v;return this;}
        public Builder amount(BigDecimal v){amount=v;return this;}
        public Builder paymentDate(LocalDateTime v){paymentDate=v;return this;}
        public Builder status(PaymentStatus v){status=v;return this;}
        public Builder bankName(String v){bankName=v;return this;}
        public Builder accountLastFour(String v){accountLastFour=v;return this;}
        public Builder routingNumber(String v){routingNumber=v;return this;}
        public BankTransferPayment build(){
            BankTransferPayment p=new BankTransferPayment();
            p.setId(id);p.setAmount(amount);p.setPaymentDate(paymentDate);p.setStatus(status);
            p.bankName=bankName;p.accountLastFour=accountLastFour;p.routingNumber=routingNumber;
            return p;
        }
    }

    public String getBankName(){return bankName;} public void setBankName(String v){bankName=v;}
    public String getAccountLastFour(){return accountLastFour;} public void setAccountLastFour(String v){accountLastFour=v;}
    public String getRoutingNumber(){return routingNumber;} public void setRoutingNumber(String v){routingNumber=v;}
}
