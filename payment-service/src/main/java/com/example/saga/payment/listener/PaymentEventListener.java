package com.example.saga.payment.listener;

import com.example.saga.common.events.InventoryFailedEvent;
import com.example.saga.common.events.OrderCreatedEvent;
import com.example.saga.payment.config.RabbitMQConfig;
import com.example.saga.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Event listener for the Choreography pattern.
 * Listens to OrderCreatedEvent to process payment
 * and InventoryFailedEvent to refund payment (compensation).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEventListener {

    private final PaymentService paymentService;

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_QUEUE)
    public void handleEvent(Object event) {
        log.info("Payment Service received event: {}", event.getClass().getSimpleName());
        
        if (event instanceof OrderCreatedEvent) {
            handleOrderCreated((OrderCreatedEvent) event);
        } else if (event instanceof InventoryFailedEvent) {
            handleInventoryFailed((InventoryFailedEvent) event);
        } else {
            log.warn("Unknown event type received: {}", event.getClass().getName());
        }
    }

    private void handleOrderCreated(OrderCreatedEvent event) {
        log.info("Processing OrderCreatedEvent for order: {}", event.getOrderId());
        paymentService.processPaymentFromEvent(event);
    }

    private void handleInventoryFailed(InventoryFailedEvent event) {
        log.info("Processing InventoryFailedEvent for order: {} - starting compensation", event.getOrderId());
        paymentService.refundPaymentFromEvent(event);
    }
}
