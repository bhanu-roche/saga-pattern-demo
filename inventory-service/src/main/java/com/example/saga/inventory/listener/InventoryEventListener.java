package com.example.saga.inventory.listener;

import com.example.saga.common.events.PaymentCompletedEvent;
import com.example.saga.inventory.config.RabbitMQConfig;
import com.example.saga.inventory.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Event listener for the Choreography pattern.
 * Listens to PaymentCompletedEvent to reserve inventory.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InventoryEventListener {

    private final InventoryService inventoryService;

    @RabbitListener(queues = RabbitMQConfig.INVENTORY_QUEUE)
    public void handleEvent(Object event) {
        log.info("Inventory Service received event: {}", event.getClass().getSimpleName());
        
        if (event instanceof PaymentCompletedEvent) {
            handlePaymentCompleted((PaymentCompletedEvent) event);
        } else {
            log.warn("Unknown event type received: {}", event.getClass().getName());
        }
    }

    private void handlePaymentCompleted(PaymentCompletedEvent event) {
        log.info("Processing PaymentCompletedEvent for order: {}", event.getOrderId());
        inventoryService.reserveInventoryFromEvent(event);
    }
}
