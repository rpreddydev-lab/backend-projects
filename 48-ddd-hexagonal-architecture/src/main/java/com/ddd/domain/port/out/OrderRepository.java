package com.ddd.domain.port.out;

import com.ddd.domain.model.Order;

import java.util.List;
import java.util.Optional;

/**
 * Output Port: OrderRepository.
 *
 * <p>This is a domain interface — defined in the domain layer.
 * The actual implementation lives in the infrastructure/adapter layer (JPA).
 * The domain only depends on this abstraction, never on JPA directly.</p>
 *
 * <p>This is the "Driven" or "Secondary" port in Hexagonal Architecture.</p>
 */
public interface OrderRepository {

    Order save(Order order);

    Optional<Order> findById(Long id);

    List<Order> findByCustomerId(String customerId);

    List<Order> findAll();

    void deleteById(Long id);
}
