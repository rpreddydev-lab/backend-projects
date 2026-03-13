package com.multitenancy.controller;

import com.multitenancy.entity.Customer;
import com.multitenancy.service.CustomerService;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public List<Customer> listCustomers() {
        return customerService.findAll();
    }

    @GetMapping("/{id}")
    public Customer getCustomer(@PathVariable Long id) {
        return customerService.findById(id);
    }

    @PostMapping
    public ResponseEntity<Customer> createCustomer(@RequestBody CreateCustomerRequest req) {
        Customer c = customerService.create(req.name(), req.email(), req.phone());
        return ResponseEntity.status(HttpStatus.CREATED).body(c);
    }

    @PutMapping("/{id}")
    public Customer updateCustomer(@PathVariable Long id,
                                    @RequestBody UpdateCustomerRequest req) {
        return customerService.update(id, req.name(), req.email(), req.phone());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCustomer(@PathVariable Long id) {
        customerService.delete(id);
    }

    public record CreateCustomerRequest(
            @NotBlank String name,
            @Email @NotBlank String email,
            String phone
    ) {}

    public record UpdateCustomerRequest(
            String name,
            String email,
            String phone
    ) {}
}
