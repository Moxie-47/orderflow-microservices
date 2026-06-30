package com.orderflow.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.order.dto.OrderEvent;
import com.orderflow.order.dto.OrderRequest;
import com.orderflow.order.model.Order;
import com.orderflow.order.model.OrderStatus;
import com.orderflow.order.model.OrderStatusHistory;
import com.orderflow.order.model.OutboxEvent;
import com.orderflow.order.repository.OrderRepository;
import com.orderflow.order.repository.OrderStatusHistoryRepository;
import com.orderflow.order.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Value("${settlement.delay-minutes:2}")
    private int settlementDelayMinutes;

    private static final BigDecimal DEFAULT_UNIT_PRICE = new BigDecimal("499.00");

    @Transactional
    public Order placeOrder(OrderRequest request, String idempotencyKey) {
        if (idempotencyKey != null) {
            var existing = orderRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) return existing.get();
        }

        Order order = new Order();
        order.setUserId(request.getUserId());
        order.setProductId(request.getProductId());
        order.setProductName("Product-" + request.getProductId());
        order.setQuantity(request.getQuantity());
        order.setAmount(DEFAULT_UNIT_PRICE.multiply(BigDecimal.valueOf(request.getQuantity())));
        order.setIdempotencyKey(idempotencyKey);
        order.setSettlesAt(LocalDateTime.now().plusMinutes(settlementDelayMinutes));
        Order saved = orderRepository.save(order);

        historyRepository.save(OrderStatusHistory.of(saved.getId(), null, OrderStatus.PENDING, "Order placed"));

        // Write to outbox in same transaction — relay will publish to Kafka
        writeOutbox("order.created", saved.getId().toString(), new OrderEvent(
                saved.getId(), saved.getUserId(), saved.getProductId(),
                saved.getProductName(), saved.getQuantity(), saved.getAmount(), "PENDING", null));
        return saved;
    }

    @Transactional
    public Order cancelOrder(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));
        if (order.getStatus() != OrderStatus.OPEN) {
            throw new IllegalStateException("Only OPEN orders can be cancelled. Current: " + order.getStatus());
        }
        OrderStatus prev = order.getStatus();
        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());
        orderRepository.save(order);
        historyRepository.save(OrderStatusHistory.of(order.getId(), prev, OrderStatus.CANCELLED, "Cancelled by user"));

        writeOutbox("order.cancelled", order.getId().toString(), new OrderEvent(
                order.getId(), order.getUserId(), order.getProductId(),
                order.getProductName(), order.getQuantity(), order.getAmount(), "CANCELLED", null));
        return order;
    }

    public List<Order> getAllOrders() { return orderRepository.findAll(); }

    public org.springframework.data.domain.Page<Order> getOrdersPaged(
            org.springframework.data.domain.Pageable pageable) {
        return orderRepository.findAllByOrderByCreatedAtDesc(pageable);
    }

    public Order getOrderById(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found: " + id));
    }

    public List<OrderStatusHistory> getOrderHistory(UUID orderId) {
        return historyRepository.findByOrderIdOrderByChangedAtAsc(orderId);
    }

    void writeOutbox(String topic, String aggregateId, Object payload) {
        try {
            outboxRepository.save(OutboxEvent.of(topic, aggregateId, objectMapper.writeValueAsString(payload)));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialise outbox event", e);
        }
    }
}
