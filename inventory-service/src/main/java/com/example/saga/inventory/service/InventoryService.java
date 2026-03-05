package com.example.saga.inventory.service;

import com.example.saga.common.dto.InventoryRequest;
import com.example.saga.common.dto.InventoryResponse;
import com.example.saga.common.enums.InventoryStatus;
import com.example.saga.common.events.*;
import com.example.saga.inventory.config.RabbitMQConfig;
import com.example.saga.inventory.entity.InventoryReservation;
import com.example.saga.inventory.repository.InventoryReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryService {

    private final InventoryReservationRepository reservationRepository;
    private final RabbitTemplate rabbitTemplate;

    /**
     * Reserve inventory (used by Orchestration pattern via REST)
     */
    @Transactional
    public InventoryResponse reserveInventory(InventoryRequest request) {
        log.info("Reserving inventory for order: {}, product: {}, quantity: {}", 
                request.getOrderId(), request.getProductId(), request.getQuantity());
        
        // Simulate inventory failure if requested
        if (request.isSimulateFailure()) {
            log.warn("SIMULATED: Inventory failure for order: {}", request.getOrderId());
            return InventoryResponse.builder()
                    .orderId(request.getOrderId())
                    .productId(request.getProductId())
                    .quantity(request.getQuantity())
                    .status(InventoryStatus.OUT_OF_STOCK)
                    .message("Simulated inventory failure - product out of stock")
                    .build();
        }
        
        // Create reservation record
        InventoryReservation reservation = InventoryReservation.builder()
                .orderId(request.getOrderId())
                .productId(request.getProductId())
                .quantity(request.getQuantity())
                .status(InventoryStatus.RESERVED)
                .message("Inventory reserved successfully")
                .build();
        
        reservation = reservationRepository.save(reservation);
        log.info("Inventory reserved with ID: {} for order: {}", reservation.getId(), request.getOrderId());
        
        return mapToResponse(reservation);
    }

    /**
     * Reserve inventory from PaymentCompletedEvent (used by Choreography pattern)
     */
    @Transactional
    public void reserveInventoryFromEvent(PaymentCompletedEvent event) {
        log.info("Reserving inventory from event for order: {}, product: {}", 
                event.getOrderId(), event.getProductId());
        
        // Simulate inventory failure if requested
        if (event.isSimulateInventoryFailure()) {
            log.warn("SIMULATED: Inventory failure for order: {}", event.getOrderId());
            
            InventoryFailedEvent failedEvent = InventoryFailedEvent.builder()
                    .orderId(event.getOrderId())
                    .productId(event.getProductId())
                    .paymentId(event.getPaymentId())
                    .reason("Simulated inventory failure - product out of stock")
                    .build();
            failedEvent.initializeEvent(event.getOrderId());
            
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.SAGA_EXCHANGE,
                    RabbitMQConfig.INVENTORY_FAILED_KEY,
                    failedEvent
            );
            log.info("Published InventoryFailedEvent for order: {}", event.getOrderId());
            return;
        }
        
        // Create reservation record
        InventoryReservation reservation = InventoryReservation.builder()
                .orderId(event.getOrderId())
                .productId(event.getProductId())
                .quantity(event.getQuantity())
                .status(InventoryStatus.RESERVED)
                .message("Inventory reserved successfully")
                .build();
        
        reservation = reservationRepository.save(reservation);
        log.info("Inventory reserved with ID: {} for order: {}", reservation.getId(), event.getOrderId());
        
        // Publish SagaCompletedEvent (final step in the saga)
        SagaCompletedEvent completedEvent = SagaCompletedEvent.builder()
                .orderId(event.getOrderId())
                .paymentId(event.getPaymentId())
                .reservationId(reservation.getId())
                .message("Saga completed successfully - Order processed!")
                .build();
        completedEvent.initializeEvent(event.getOrderId());
        
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.SAGA_EXCHANGE,
                RabbitMQConfig.SAGA_COMPLETED_KEY,
                completedEvent
        );
        log.info("Published SagaCompletedEvent for order: {}", event.getOrderId());
    }

    /**
     * Release inventory (compensation)
     */
    @Transactional
    public InventoryResponse releaseInventory(String reservationId) {
        log.info("COMPENSATION: Releasing inventory reservation: {}", reservationId);
        
        InventoryReservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("Reservation not found: " + reservationId));
        
        reservation.setStatus(InventoryStatus.RELEASED);
        reservation.setMessage("Inventory released due to saga compensation");
        reservation = reservationRepository.save(reservation);
        
        log.info("Inventory {} released for order: {}", reservationId, reservation.getOrderId());
        
        return mapToResponse(reservation);
    }

    public InventoryResponse getReservation(String reservationId) {
        return reservationRepository.findById(reservationId)
                .map(this::mapToResponse)
                .orElseThrow(() -> new RuntimeException("Reservation not found: " + reservationId));
    }

    private InventoryResponse mapToResponse(InventoryReservation reservation) {
        return InventoryResponse.builder()
                .reservationId(reservation.getId())
                .orderId(reservation.getOrderId())
                .productId(reservation.getProductId())
                .quantity(reservation.getQuantity())
                .status(reservation.getStatus())
                .message(reservation.getMessage())
                .build();
    }
}
