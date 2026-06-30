package com.orderflow.portfolio.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "wallet")
@Getter @Setter @NoArgsConstructor
public class Wallet {

    @Id
    private String userId;

    @Column(nullable = false)
    private BigDecimal balance;

    // Funds reserved for open orders (not yet settled)
    @Column(nullable = false)
    private BigDecimal reservedBalance = BigDecimal.ZERO;

    private LocalDateTime updatedAt = LocalDateTime.now();

    public static Wallet forUser(String userId, BigDecimal initialBalance) {
        Wallet w = new Wallet();
        w.setUserId(userId);
        w.setBalance(initialBalance);
        return w;
    }
}
