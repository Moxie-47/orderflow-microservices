package com.orderflow.portfolio.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transactions")
@Getter @Setter @NoArgsConstructor
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String userId;

    // BUY, SELL, CREDIT, DEBIT
    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private BigDecimal balanceAfter;

    private UUID refOrderId;
    private String description;

    private LocalDateTime createdAt = LocalDateTime.now();

    public static Transaction of(String userId, String type, BigDecimal amount,
                                  BigDecimal balanceAfter, UUID refOrderId, String description) {
        Transaction t = new Transaction();
        t.setUserId(userId);
        t.setType(type);
        t.setAmount(amount);
        t.setBalanceAfter(balanceAfter);
        t.setRefOrderId(refOrderId);
        t.setDescription(description);
        return t;
    }
}
