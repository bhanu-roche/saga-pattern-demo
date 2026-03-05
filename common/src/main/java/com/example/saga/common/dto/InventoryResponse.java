package com.example.saga.common.dto;

import com.example.saga.common.enums.InventoryStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryResponse {
    private String reservationId;
    private String orderId;
    private String productId;
    private Integer quantity;
    private InventoryStatus status;
    private String message;
}
