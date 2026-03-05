package com.example.saga.inventory.controller;

import com.example.saga.common.dto.InventoryRequest;
import com.example.saga.common.dto.InventoryResponse;
import com.example.saga.inventory.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for Inventory Service.
 * Used by the Orchestration pattern for synchronous inventory operations.
 */
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
@Slf4j
public class InventoryController {

    private final InventoryService inventoryService;

    /**
     * Reserve inventory (called by Orchestrator)
     */
    @PostMapping("/reserve")
    public ResponseEntity<InventoryResponse> reserveInventory(@RequestBody InventoryRequest request) {
        log.info("Received inventory reservation request for order: {}", request.getOrderId());
        InventoryResponse response = inventoryService.reserveInventory(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Release inventory (called by Orchestrator for compensation)
     */
    @PostMapping("/release/{reservationId}")
    public ResponseEntity<InventoryResponse> releaseInventory(@PathVariable String reservationId) {
        log.info("Received release request for reservation: {}", reservationId);
        InventoryResponse response = inventoryService.releaseInventory(reservationId);
        return ResponseEntity.ok(response);
    }

    /**
     * Get reservation by ID
     */
    @GetMapping("/{reservationId}")
    public ResponseEntity<InventoryResponse> getReservation(@PathVariable String reservationId) {
        InventoryResponse response = inventoryService.getReservation(reservationId);
        return ResponseEntity.ok(response);
    }
}
