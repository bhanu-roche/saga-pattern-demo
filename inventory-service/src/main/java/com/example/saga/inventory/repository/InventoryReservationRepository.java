package com.example.saga.inventory.repository;

import com.example.saga.common.enums.InventoryStatus;
import com.example.saga.inventory.entity.InventoryReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, String> {
    Optional<InventoryReservation> findByOrderId(String orderId);
    List<InventoryReservation> findByProductId(String productId);
    List<InventoryReservation> findByStatus(InventoryStatus status);
}
