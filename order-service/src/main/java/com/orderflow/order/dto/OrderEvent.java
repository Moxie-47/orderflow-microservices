package com.orderflow.order.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderEvent {
    private UUID orderId;
    private String userId;
    private String productId;
    private String productName;
    private Integer quantity;
    private BigDecimal amount;
    private String status; // "CONFIRMED" or "FAILED"
    private String reason; // failure reason, null on success
}
