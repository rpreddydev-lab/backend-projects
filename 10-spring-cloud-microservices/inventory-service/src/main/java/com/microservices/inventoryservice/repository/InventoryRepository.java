package com.microservices.inventoryservice.repository;

import com.microservices.inventoryservice.model.InventoryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryRepository extends JpaRepository<InventoryItem, Long> {
    Optional<InventoryItem> findByProductCode(String productCode);

    @Query("SELECT i FROM InventoryItem i WHERE i.availableQuantity <= :threshold")
    List<InventoryItem> findLowStockItems(int threshold);
}
