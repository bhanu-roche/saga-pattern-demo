package com.example.saga.order.listener;

import com.example.saga.common.events.*;
import com.example.saga.order.config.RabbitMQConfig;
import com.example.saga.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Event listener for the Choreography pattern.
 * Listens to saga completion and failure events.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventListener {

    private final OrderService orderService;

    @RabbitListener(queues = RabbitMQConfig.ORDER_QUEUE)
    public void handleEvent(Object event) {
        log.info("Order Service received event: {}", event.getClass().getSimpleName());
        
        if (event instanceof SagaCompletedEvent) {
            handleSagaCompleted((SagaCompletedEvent) event);
        } else if (event instanceof PaymentFailedEvent) {
            handlePaymentFailed((PaymentFailedEvent) event);
        } else if (event instanceof PaymentRefundedEvent) {
            handlePaymentRefunded((PaymentRefundedEvent) event);
        } else {
            log.warn("Unknown event type received: {}", event.getClass().getName());
        }
    }

    private void handleSagaCompleted(SagaCompletedEvent event) {
        log.info("=== CHOREOGRAPHY Saga COMPLETED for order: {} ===", event.getOrderId());
        orderService.completeOrder(
                event.getOrderId(),
                event.getPaymentId(),
                event.getReservationId()
        );
    }

    private void handlePaymentFailed(PaymentFailedEvent event) {
        log.info("=== CHOREOGRAPHY Saga FAILED (payment) for order: {} ===", event.getOrderId());
        orderService.failOrder(event.getOrderId(), "Payment failed: " + event.getReason());
    }

    private void handlePaymentRefunded(PaymentRefundedEvent event) {
        log.info("=== CHOREOGRAPHY Saga FAILED (compensated) for order: {} ===", event.getOrderId());
        orderService.failOrder(
                event.getOrderId(),
                "Inventory reservation failed. Payment of $" + event.getAmount() + " refunded. Reason: " + event.getReason()
        );
    }
}
