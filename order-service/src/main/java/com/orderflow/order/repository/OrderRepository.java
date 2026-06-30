package com.orderflow.order.repository;

import com.orderflow.order.model.Order;
import com.orderflow.order.model.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    List<Order> findByStatus(OrderStatus status);
    List<Order> findByStatusAndSettlesAtBefore(OrderStatus status, LocalDateTime cutoff);
    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    Page<Order> findAllByOrderByCreatedAtDesc(Pageable pageable);
    Page<Order> findByUserIdOrderByCreatedAtDesc(String userId, Pageable pageable);
}
