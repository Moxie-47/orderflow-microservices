package com.orderflow.portfolio.repository;

import com.orderflow.portfolio.model.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WalletRepository extends JpaRepository<Wallet, String> {}
