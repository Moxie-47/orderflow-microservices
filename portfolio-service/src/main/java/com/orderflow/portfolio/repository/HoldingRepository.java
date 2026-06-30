package com.orderflow.portfolio.repository;

import com.orderflow.portfolio.model.Holding;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HoldingRepository extends JpaRepository<Holding, UUID> {
    List<Holding> findByUserId(String userId);
    Optional<Holding> findByUserIdAndSymbol(String userId, String symbol);
}
