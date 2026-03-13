package com.ddd.adapter.out.persistence;

import com.ddd.domain.model.*;
import com.ddd.domain.port.out.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Outbound Adapter: JPA implementation of the OrderRepository port.
 *
 * <p>This adapter lives in the infrastructure layer and implements the domain port.
 * It maps between the domain model (Order) and the JPA entity (OrderJpaEntity).</p>
 */
@Component
@RequiredArgsConstructor
public class OrderPersistenceAdapter implements OrderRepository {

    private final SpringDataOrderRepository jpaRepo;

    @Override
    public Order save(Order order) {
        OrderJpaEntity entity = toJpaEntity(order);
        OrderJpaEntity saved  = jpaRepo.save(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<Order> findById(Long id) {
        return jpaRepo.findById(id).map(this::toDomain);
    }

    @Override
    public List<Order> findByCustomerId(String customerId) {
        return jpaRepo.findByCustomerId(customerId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Order> findAll() {
        return jpaRepo.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        jpaRepo.deleteById(id);
    }

    // -------------------------------------------------------------------
    // Mapping
    // -------------------------------------------------------------------

    private OrderJpaEntity toJpaEntity(Order order) {
        OrderJpaEntity entity = new OrderJpaEntity();
        entity.setId(order.getId());
        entity.setCustomerId(order.getCustomerId().value());
        entity.setStatus(order.getStatus().name());
        entity.setTotalAmount(order.getTotalAmount().amount());
        entity.setCurrency(order.getTotalAmount().currency());
        entity.setCreatedAt(order.getCreatedAt());
        entity.setUpdatedAt(order.getUpdatedAt());

        List<OrderItemJpaEntity> itemEntities = new ArrayList<>();
        for (OrderItem item : order.getItems()) {
            OrderItemJpaEntity itemEntity = new OrderItemJpaEntity();
            itemEntity.setId(item.getId());
            itemEntity.setOrder(entity);
            itemEntity.setProductId(item.getProductId());
            itemEntity.setProductName(item.getProductName());
            itemEntity.setQuantity(item.getQuantity());
            itemEntity.setUnitPrice(item.getUnitPrice().amount());
            itemEntity.setCurrency(item.getUnitPrice().currency());
            itemEntities.add(itemEntity);
        }
        entity.setItems(itemEntities);
        return entity;
    }

    private Order toDomain(OrderJpaEntity entity) {
        List<OrderItem> items = entity.getItems().stream()
                .map(i -> OrderItem.reconstitute(
                        i.getId(), entity.getId(),
                        i.getProductId(), i.getProductName(),
                        i.getQuantity(), i.getUnitPrice(), i.getCurrency()))
                .toList();

        return Order.reconstitute(
                entity.getId(),
                CustomerId.of(entity.getCustomerId()),
                OrderStatus.valueOf(entity.getStatus()),
                items,
                Money.of(entity.getTotalAmount(), entity.getCurrency()),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
