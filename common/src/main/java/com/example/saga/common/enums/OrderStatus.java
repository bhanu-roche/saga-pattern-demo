package com.example.saga.common.enums;

public enum OrderStatus {
    PENDING,
    PAYMENT_PROCESSING,
    PAYMENT_COMPLETED,
    INVENTORY_RESERVING,
    COMPLETED,
    FAILED,
    COMPENSATING,
    CANCELLED
}
