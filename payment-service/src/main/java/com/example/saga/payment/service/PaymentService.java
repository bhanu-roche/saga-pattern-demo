package com.example.saga.payment.service;

import com.example.saga.common.dto.PaymentRequest;
import com.example.saga.common.dto.PaymentResponse;
import com.example.saga.common.enums.PaymentStatus;
import com.example.saga.common.events.*;
import com.example.saga.payment.config.RabbitMQConfig;
import com.example.saga.payment.entity.Payment;
import com.example.saga.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final RabbitTemplate rabbitTemplate;

    /**
     * Process payment (used by Orchestration pattern via REST)
     */
    @Transactional
    public PaymentResponse processPayment(PaymentRequest request) {
        log.info("Processing payment for order: {}", request.getOrderId());
        
        // Simulate payment failure if requested
        if (request.isSimulateFailure()) {
            log.warn("SIMULATED: Payment failure for order: {}", request.getOrderId());
            return PaymentResponse.builder()
                    .orderId(request.getOrderId())
                    .amount(request.getAmount())
                    .status(PaymentStatus.FAILED)
                    .message("Simulated payment failure - insufficient funds")
                    .build();
        }
        
        // Create payment record
        Payment payment = Payment.builder()
                .orderId(request.getOrderId())
                .customerId(request.getCustomerId())
                .amount(request.getAmount())
                .status(PaymentStatus.COMPLETED)
                .message("Payment processed successfully")
                .build();
        
        payment = paymentRepository.save(payment);
        log.info("Payment completed with ID: {} for order: {}", payment.getId(), request.getOrderId());
        
        return mapToResponse(payment);
    }

    /**
     * Process payment from OrderCreatedEvent (used by Choreography pattern)
     */
    @Transactional
    public void processPaymentFromEvent(OrderCreatedEvent event) {
        log.info("Processing payment from event for order: {}", event.getOrderId());
        
        // Simulate payment failure if requested
        if (event.isSimulatePaymentFailure()) {
            log.warn("SIMULATED: Payment failure for order: {}", event.getOrderId());
            
            PaymentFailedEvent failedEvent = PaymentFailedEvent.builder()
                    .orderId(event.getOrderId())
                    .reason("Simulated payment failure - insufficient funds")
                    .build();
            failedEvent.initializeEvent(event.getOrderId());
            
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.SAGA_EXCHANGE,
                    RabbitMQConfig.PAYMENT_FAILED_KEY,
                    failedEvent
            );
            log.info("Published PaymentFailedEvent for order: {}", event.getOrderId());
            return;
        }
        
        // Create payment record
        Payment payment = Payment.builder()
                .orderId(event.getOrderId())
                .customerId(event.getCustomerId())
                .amount(event.getAmount())
                .status(PaymentStatus.COMPLETED)
                .message("Payment processed successfully")
                .build();
        
        payment = paymentRepository.save(payment);
        log.info("Payment completed with ID: {} for order: {}", payment.getId(), event.getOrderId());
        
        // Publish PaymentCompletedEvent
        PaymentCompletedEvent completedEvent = PaymentCompletedEvent.builder()
                .orderId(event.getOrderId())
                .paymentId(payment.getId())
                .customerId(event.getCustomerId())
                .productId(event.getProductId())
                .quantity(event.getQuantity())
                .amount(event.getAmount())
                .simulateInventoryFailure(event.isSimulateInventoryFailure())
                .build();
        completedEvent.initializeEvent(event.getOrderId());
        
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.SAGA_EXCHANGE,
                RabbitMQConfig.PAYMENT_COMPLETED_KEY,
                completedEvent
        );
        log.info("Published PaymentCompletedEvent for order: {}", event.getOrderId());
    }

    /**
     * Refund payment (used by Orchestration pattern via REST)
     */
    @Transactional
    public PaymentResponse refundPayment(String paymentId) {
        log.info("COMPENSATION: Refunding payment: {}", paymentId);
        
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new RuntimeException("Payment not found: " + paymentId));
        
        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setMessage("Payment refunded due to saga compensation");
        payment = paymentRepository.save(payment);
        
        log.info("Payment {} refunded for order: {}", paymentId, payment.getOrderId());
        
        return mapToResponse(payment);
    }

    /**
     * Refund payment from InventoryFailedEvent (used by Choreography pattern)
     */
    @Transactional
    public void refundPaymentFromEvent(InventoryFailedEvent event) {
        log.info("COMPENSATION: Refunding payment for order: {} due to inventory failure", event.getOrderId());
        
        Payment payment = paymentRepository.findByOrderId(event.getOrderId())
                .orElseThrow(() -> new RuntimeException("Payment not found for order: " + event.getOrderId()));
        
        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setMessage("Payment refunded - inventory reservation failed: " + event.getReason());
        payment = paymentRepository.save(payment);
        
        log.info("Payment {} refunded for order: {}", payment.getId(), event.getOrderId());
        
        // Publish PaymentRefundedEvent
        PaymentRefundedEvent refundedEvent = PaymentRefundedEvent.builder()
                .orderId(event.getOrderId())
                .paymentId(payment.getId())
                .amount(payment.getAmount())
                .reason(event.getReason())
                .build();
        refundedEvent.initializeEvent(event.getOrderId());
        
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.SAGA_EXCHANGE,
                RabbitMQConfig.PAYMENT_REFUNDED_KEY,
                refundedEvent
        );
        log.info("Published PaymentRefundedEvent for order: {}", event.getOrderId());
    }

    public PaymentResponse getPayment(String paymentId) {
        return paymentRepository.findById(paymentId)
                .map(this::mapToResponse)
                .orElseThrow(() -> new RuntimeException("Payment not found: " + paymentId));
    }

    private PaymentResponse mapToResponse(Payment payment) {
        return PaymentResponse.builder()
                .paymentId(payment.getId())
                .orderId(payment.getOrderId())
                .amount(payment.getAmount())
                .status(payment.getStatus())
                .message(payment.getMessage())
                .build();
    }
}
