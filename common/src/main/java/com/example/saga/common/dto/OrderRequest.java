package com.example.saga.common.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderRequest {
    private String productId;
    private Integer quantity;
    private BigDecimal amount;
    private String customerId;
    
    // Flags for simulating failures (demo purposes)
    private boolean simulatePaymentFailure;
    private boolean simulateInventoryFailure;
}
