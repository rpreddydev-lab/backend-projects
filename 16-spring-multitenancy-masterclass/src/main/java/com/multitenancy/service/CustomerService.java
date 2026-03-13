package com.multitenancy.service;

import com.multitenancy.context.TenantContext;
import com.multitenancy.entity.Customer;
import com.multitenancy.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public List<Customer> findAll() {
        return customerRepository.findByTenantId(currentTenant());
    }

    public Customer findById(Long id) {
        return customerRepository.findByIdAndTenantId(id, currentTenant())
                .orElseThrow(() -> new NoSuchElementException(
                        "Customer " + id + " not found for tenant " + currentTenant()));
    }

    @Transactional
    public Customer create(String name, String email, String phone) {
        if (customerRepository.existsByEmailAndTenantId(email, currentTenant())) {
            throw new IllegalArgumentException(
                    "Email '" + email + "' already registered for tenant " + currentTenant());
        }
        Customer c = new Customer(name, email, phone);
        c.setTenantId(currentTenant());
        return customerRepository.save(c);
    }

    @Transactional
    public Customer update(Long id, String name, String email, String phone) {
        Customer c = findById(id);
        if (name != null) c.setName(name);
        if (email != null) c.setEmail(email);
        if (phone != null) c.setPhone(phone);
        return customerRepository.save(c);
    }

    @Transactional
    public void delete(Long id) {
        if (!customerRepository.existsByIdAndTenantId(id, currentTenant())) {
            throw new NoSuchElementException(
                    "Customer " + id + " not found for tenant " + currentTenant());
        }
        customerRepository.deleteByIdAndTenantId(id, currentTenant());
    }

    private String currentTenant() {
        String tenant = TenantContext.getTenantId();
        if (tenant == null || tenant.isBlank()) {
            throw new IllegalStateException("No tenant set in TenantContext");
        }
        return tenant;
    }
}
