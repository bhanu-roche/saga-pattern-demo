package com.example.saga.order.service;

import com.example.saga.common.dto.OrderRequest;
import com.example.saga.common.dto.OrderResponse;
import com.example.saga.common.enums.OrderStatus;
import com.example.saga.common.events.*;
import com.example.saga.order.config.RabbitMQConfig;
import com.example.saga.order.entity.Order;
import com.example.saga.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final RabbitTemplate rabbitTemplate;

    /**
     * Creates an order and publishes OrderCreatedEvent for choreography pattern
     */
    @Transactional
    public OrderResponse createOrderChoreography(OrderRequest request) {
        log.info("Creating order using CHOREOGRAPHY pattern for product: {}", request.getProductId());
        
        // Create the order
        Order order = Order.builder()
                .customerId(request.getCustomerId())
                .productId(request.getProductId())
                .quantity(request.getQuantity())
                .amount(request.getAmount())
                .status(OrderStatus.PENDING)
                .message("Order created, initiating saga...")
                .build();
        
        order = orderRepository.save(order);
        log.info("Order created with ID: {}", order.getId());
        
        // Publish OrderCreatedEvent to start the saga
        OrderCreatedEvent event = OrderCreatedEvent.builder()
                .orderId(order.getId())
                .customerId(order.getCustomerId())
                .productId(order.getProductId())
                .quantity(order.getQuantity())
                .amount(order.getAmount())
                .simulatePaymentFailure(request.isSimulatePaymentFailure())
                .simulateInventoryFailure(request.isSimulateInventoryFailure())
                .build();
        event.initializeEvent(order.getId());
        
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.SAGA_EXCHANGE,
                RabbitMQConfig.ORDER_CREATED_KEY,
                event
        );
        log.info("Published OrderCreatedEvent for order: {}", order.getId());
        
        return mapToResponse(order);
    }

    /**
     * Updates order status based on saga events
     */
    @Transactional
    public void updateOrderStatus(String orderId, OrderStatus status, String message) {
        orderRepository.findById(orderId).ifPresent(order -> {
            order.setStatus(status);
            order.setMessage(message);
            orderRepository.save(order);
            log.info("Order {} status updated to: {}", orderId, status);
        });
    }

    /**
     * Updates order with payment information
     */
    @Transactional
    public void updateOrderWithPayment(String orderId, String paymentId) {
        orderRepository.findById(orderId).ifPresent(order -> {
            order.setPaymentId(paymentId);
            order.setStatus(OrderStatus.PAYMENT_COMPLETED);
            order.setMessage("Payment completed, reserving inventory...");
            orderRepository.save(order);
            log.info("Order {} updated with payment ID: {}", orderId, paymentId);
        });
    }

    /**
     * Marks order as completed (saga success)
     */
    @Transactional
    public void completeOrder(String orderId, String paymentId, String reservationId) {
        orderRepository.findById(orderId).ifPresent(order -> {
            order.setPaymentId(paymentId);
            order.setReservationId(reservationId);
            order.setStatus(OrderStatus.COMPLETED);
            order.setMessage("Order completed successfully!");
            orderRepository.save(order);
            log.info("Order {} completed successfully!", orderId);
        });
    }

    /**
     * Marks order as failed (saga failure)
     */
    @Transactional
    public void failOrder(String orderId, String reason) {
        orderRepository.findById(orderId).ifPresent(order -> {
            order.setStatus(OrderStatus.FAILED);
            order.setMessage("Order failed: " + reason);
            orderRepository.save(order);
            log.info("Order {} failed: {}", orderId, reason);
        });
    }

    public OrderResponse getOrder(String orderId) {
        return orderRepository.findById(orderId)
                .map(this::mapToResponse)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));
    }

    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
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
}
