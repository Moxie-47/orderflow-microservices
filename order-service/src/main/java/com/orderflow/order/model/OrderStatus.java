package com.orderflow.order.model;

public enum OrderStatus {
    PENDING,            // awaiting inventory stock validation
    OPEN,               // stock confirmed, awaiting settlement date
    PENDING_SETTLEMENT, // settlement date reached, processing
    SETTLED,            // fully settled — holdings updated downstream
    FAILED,             // inventory validation failed (no stock)
    CANCELLED           // cancelled by user while OPEN
}
