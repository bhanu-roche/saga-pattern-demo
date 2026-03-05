package com.example.saga.common.events;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public abstract class BaseEvent implements Serializable {
    private String eventId;
    private String orderId;
    private LocalDateTime timestamp;
    
    // Flags for failure simulation
    private boolean simulatePaymentFailure;
    private boolean simulateInventoryFailure;
    
    public void initializeEvent(String orderId) {
        this.eventId = UUID.randomUUID().toString();
        this.orderId = orderId;
        this.timestamp = LocalDateTime.now();
    }
}
