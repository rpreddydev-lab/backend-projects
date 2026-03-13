package com.jpa.masterclass.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * LESSON: SINGLE_TABLE subclass 1.
 * @DiscriminatorValue("CREDIT_CARD") stored in "payment_type" column.
 * CC-specific columns are nullable at DB level (other subtypes won't use them).
 */
@Entity
@DiscriminatorValue("CREDIT_CARD")
public class CreditCardPayment extends Payment {

    private String cardLastFour;
    private String cardBrand;
    private String billingZip;

    public CreditCardPayment() {}

    public static Builder builder() { return new Builder(); }
    public static final class Builder {
        private Long id; private BigDecimal amount; private LocalDateTime paymentDate;
        private PaymentStatus status;
        private String cardLastFour, cardBrand, billingZip;
        public Builder id(Long v){id=v;return this;}
        public Builder amount(BigDecimal v){amount=v;return this;}
        public Builder paymentDate(LocalDateTime v){paymentDate=v;return this;}
        public Builder status(PaymentStatus v){status=v;return this;}
        public Builder cardLastFour(String v){cardLastFour=v;return this;}
        public Builder cardBrand(String v){cardBrand=v;return this;}
        public Builder billingZip(String v){billingZip=v;return this;}
        public CreditCardPayment build(){
            CreditCardPayment p=new CreditCardPayment();
            p.setId(id);p.setAmount(amount);p.setPaymentDate(paymentDate);p.setStatus(status);
            p.cardLastFour=cardLastFour;p.cardBrand=cardBrand;p.billingZip=billingZip;
            return p;
        }
    }

    public String getCardLastFour(){return cardLastFour;} public void setCardLastFour(String v){cardLastFour=v;}
    public String getCardBrand(){return cardBrand;} public void setCardBrand(String v){cardBrand=v;}
    public String getBillingZip(){return billingZip;} public void setBillingZip(String v){billingZip=v;}
}
