package com.example.saga.order.saga;

import com.example.saga.common.dto.*;
import com.example.saga.common.enums.OrderStatus;
import com.example.saga.common.enums.PaymentStatus;
import com.example.saga.common.enums.InventoryStatus;
import com.example.saga.order.entity.Order;
import com.example.saga.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

/**
 * Saga Orchestrator for the Orchestration Pattern.
 * This service coordinates the distributed transaction across multiple services
 * using synchronous HTTP calls.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SagaOrchestrator {

    private final OrderRepository orderRepository;
    private final RestTemplate restTemplate;

    @Value("${services.payment.url}")
    private String paymentServiceUrl;

    @Value("${services.inventory.url}")
    private String inventoryServiceUrl;

    /**
     * Executes the saga using the Orchestration pattern.
     * The orchestrator controls the flow and handles compensation on failures.
     */
    @Transactional
    public OrderResponse executeSaga(OrderRequest request) {
        log.info("=== Starting ORCHESTRATION Saga for product: {} ===", request.getProductId());
        
        // Step 1: Create Order
        Order order = createOrder(request);
        log.info("Step 1: Order created with ID: {}", order.getId());

        PaymentResponse paymentResponse = null;
        
        try {
            // Step 2: Process Payment
            order.setStatus(OrderStatus.PAYMENT_PROCESSING);
            order.setMessage("Processing payment...");
            orderRepository.save(order);
            
            paymentResponse = processPayment(order, request.isSimulatePaymentFailure());
            
            if (paymentResponse.getStatus() != PaymentStatus.COMPLETED) {
                throw new RuntimeException("Payment failed: " + paymentResponse.getMessage());
            }
            
            order.setPaymentId(paymentResponse.getPaymentId());
            order.setStatus(OrderStatus.PAYMENT_COMPLETED);
            order.setMessage("Payment completed, reserving inventory...");
            orderRepository.save(order);
            log.info("Step 2: Payment completed with ID: {}", paymentResponse.getPaymentId());

            // Step 3: Reserve Inventory
            order.setStatus(OrderStatus.INVENTORY_RESERVING);
            orderRepository.save(order);
            
            InventoryResponse inventoryResponse = reserveInventory(order, request.isSimulateInventoryFailure());
            
            if (inventoryResponse.getStatus() != InventoryStatus.RESERVED) {
                throw new InventoryFailedException("Inventory reservation failed: " + inventoryResponse.getMessage(), 
                        paymentResponse.getPaymentId());
            }
            
            order.setReservationId(inventoryResponse.getReservationId());
            order.setStatus(OrderStatus.COMPLETED);
            order.setMessage("Order completed successfully!");
            orderRepository.save(order);
            log.info("Step 3: Inventory reserved with ID: {}", inventoryResponse.getReservationId());
            
            log.info("=== ORCHESTRATION Saga COMPLETED successfully for order: {} ===", order.getId());
            
        } catch (InventoryFailedException e) {
            log.error("Inventory failed, starting compensation...");
            
            // Compensate: Refund payment
            compensatePayment(e.getPaymentId(), order.getId());
            
            order.setStatus(OrderStatus.FAILED);
            order.setMessage("Order failed: " + e.getMessage() + " (Payment refunded)");
            orderRepository.save(order);
            
            log.info("=== ORCHESTRATION Saga FAILED with compensation for order: {} ===", order.getId());
            
        } catch (Exception e) {
            log.error("Saga failed: {}", e.getMessage());
            
            order.setStatus(OrderStatus.FAILED);
            order.setMessage("Order failed: " + e.getMessage());
            orderRepository.save(order);
            
            log.info("=== ORCHESTRATION Saga FAILED for order: {} ===", order.getId());
        }

        return mapToResponse(order);
    }

    private Order createOrder(OrderRequest request) {
        Order order = Order.builder()
                .customerId(request.getCustomerId())
                .productId(request.getProductId())
                .quantity(request.getQuantity())
                .amount(request.getAmount())
                .status(OrderStatus.PENDING)
                .message("Order created, starting saga...")
                .build();
        return orderRepository.save(order);
    }

    private PaymentResponse processPayment(Order order, boolean simulateFailure) {
        PaymentRequest paymentRequest = PaymentRequest.builder()
                .orderId(order.getId())
                .customerId(order.getCustomerId())
                .amount(order.getAmount())
                .simulateFailure(simulateFailure)
                .build();

        log.info("Calling Payment Service for order: {}", order.getId());
        
        ResponseEntity<PaymentResponse> response = restTemplate.postForEntity(
                paymentServiceUrl + "/api/payments/process",
                paymentRequest,
                PaymentResponse.class
        );

        return response.getBody();
    }

    private InventoryResponse reserveInventory(Order order, boolean simulateFailure) {
        InventoryRequest inventoryRequest = InventoryRequest.builder()
                .orderId(order.getId())
                .productId(order.getProductId())
                .quantity(order.getQuantity())
                .simulateFailure(simulateFailure)
                .build();

        log.info("Calling Inventory Service for order: {}", order.getId());
        
        ResponseEntity<InventoryResponse> response = restTemplate.postForEntity(
                inventoryServiceUrl + "/api/inventory/reserve",
                inventoryRequest,
                InventoryResponse.class
        );

        return response.getBody();
    }

    private void compensatePayment(String paymentId, String orderId) {
        log.info("COMPENSATION: Refunding payment {} for order {}", paymentId, orderId);
        
        try {
            restTemplate.postForEntity(
                    paymentServiceUrl + "/api/payments/refund/" + paymentId,
                    null,
                    PaymentResponse.class
            );
            log.info("Payment {} refunded successfully", paymentId);
        } catch (Exception e) {
            log.error("Failed to refund payment {}: {}", paymentId, e.getMessage());
            // In production, this should trigger a manual intervention or retry mechanism
        }
    }

    private OrderResponse mapToResponse(Order order) {
        return OrderResponse.builder()
                .orderId(order.getId())
                .customerId(order.getCustomerId())
                .productId(order.getProductId())
                .quantity(order.getQuantity())
                .amount(order.getAmount())
                .status(order.getStatus())
                .message(order.getMessage())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    /**
     * Custom exception to carry payment ID for compensation
     */
    private static class InventoryFailedException extends RuntimeException {
        private final String paymentId;

        public InventoryFailedException(String message, String paymentId) {
            super(message);
            this.paymentId = paymentId;
        }

        public String getPaymentId() {
            return paymentId;
        }
    }
}
