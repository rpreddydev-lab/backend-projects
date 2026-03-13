package com.batchmaster.reader;

import com.batchmaster.domain.Customer;
import org.springframework.batch.item.file.mapping.FieldSetMapper;
import org.springframework.batch.item.file.transform.FieldSet;
import org.springframework.validation.BindException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Custom FieldSetMapper that handles LocalDate and BigDecimal conversion
 * for Customer CSV rows. Demonstrates the FieldSetMapper pattern
 * for complex type conversions not handled by BeanWrapperFieldSetMapper.
 */
public class CustomerFieldSetMapper implements FieldSetMapper<Customer> {

    @Override
    public Customer mapFieldSet(FieldSet fieldSet) throws BindException {
        Customer customer = new Customer();
        customer.setFirstName(fieldSet.readString("firstName"));
        customer.setLastName(fieldSet.readString("lastName"));
        customer.setEmail(fieldSet.readString("email"));
        customer.setPhone(fieldSet.readString("phone"));
        customer.setAddressLine1(fieldSet.readString("addressLine1"));
        customer.setCity(fieldSet.readString("city"));
        customer.setState(fieldSet.readString("state"));
        customer.setPostalCode(fieldSet.readString("postalCode"));
        customer.setCountry(fieldSet.readString("country"));

        String dob = fieldSet.readString("dateOfBirth");
        if (dob != null && !dob.isBlank()) {
            customer.setDateOfBirth(LocalDate.parse(dob));
        }

        String purchases = fieldSet.readString("totalPurchases");
        if (purchases != null && !purchases.isBlank()) {
            try {
                customer.setTotalPurchases(new BigDecimal(purchases));
            } catch (NumberFormatException e) {
                customer.setTotalPurchases(BigDecimal.ZERO);
            }
        }

        customer.setTier(fieldSet.readString("tier"));
        customer.setStatus(fieldSet.readString("status"));
        return customer;
    }
}
