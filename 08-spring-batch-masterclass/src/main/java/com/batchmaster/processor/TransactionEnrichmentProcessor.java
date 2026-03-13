package com.batchmaster.processor;

import com.batchmaster.domain.Customer;
import com.batchmaster.domain.StagingTransaction;
import com.batchmaster.domain.Transaction;
import com.batchmaster.repository.CustomerRepository;
import com.batchmaster.repository.ProductRepository;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Enriches a {@link StagingTransaction} into a full {@link Transaction}:
 * <ul>
 *   <li>Resolves customer by email → sets customerId and customerName</li>
 *   <li>Resolves product by SKU   → sets productName</li>
 *   <li>Defaults missing fields</li>
 * </ul>
 *
 * If the customer cannot be found, the item is skipped (null returned).
 * Demonstrates: ItemProcessor that performs lookups and transforms entity type.
 */
@Component
public class TransactionEnrichmentProcessor implements ItemProcessor<StagingTransaction, Transaction> {

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private ProductRepository productRepository;

    @Override
    public Transaction process(StagingTransaction staging) {
        // Skip already-processed rows
        if (staging.isProcessed()) {
            return null;
        }

        Optional<Customer> customerOpt = customerRepository.findByEmail(staging.getCustomerEmail());
        if (customerOpt.isEmpty()) {
            // Can't enrich without customer — skip this row
            return null;
        }
        Customer customer = customerOpt.get();

        Transaction txn = new Transaction();
        txn.setReferenceNumber(staging.getReferenceNumber());
        txn.setCustomerId(customer.getId());
        txn.setCustomerName(customer.getFirstName() + " " + customer.getLastName());
        txn.setProductSku(staging.getProductSku());
        txn.setAmount(staging.getAmount() != null ? staging.getAmount() : BigDecimal.ZERO);
        txn.setTaxAmount(BigDecimal.ZERO);
        txn.setDiscountAmount(BigDecimal.ZERO);
        txn.setCurrency(staging.getCurrency() != null ? staging.getCurrency() : "USD");
        txn.setStatus(staging.getStatus() != null ? staging.getStatus() : "PENDING");
        txn.setPaymentMethod(staging.getPaymentMethod());
        txn.setTransactionDate(staging.getTransactionDate());
        txn.setChannel(staging.getChannel());

        // Optionally enrich product name
        productRepository.findBySku(staging.getProductSku()).ifPresent(p ->
                txn.setProductName(p.getName()));

        return txn;
    }
}
