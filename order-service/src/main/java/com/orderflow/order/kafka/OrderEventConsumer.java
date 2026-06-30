package com.orderflow.order.kafka;

import com.orderflow.order.dto.OrderEvent;
import com.orderflow.order.model.OrderStatus;
import com.orderflow.order.model.OrderStatusHistory;
import com.orderflow.order.repository.OrderRepository;
import com.orderflow.order.repository.OrderStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventConsumer {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;

    @KafkaListener(topics = {"order.confirmed", "order.failed"}, groupId = "order-service-group")
    @Transactional
    public void handleOrderResult(OrderEvent event) {
        orderRepository.findById(UUID.fromString(event.getOrderId().toString())).ifPresent(order -> {
            OrderStatus prev = order.getStatus();
            // "CONFIRMED" from inventory → OPEN (stock validated, awaiting settlement)
            // "FAILED"    from inventory → FAILED (insufficient stock)
            OrderStatus next = "CONFIRMED".equals(event.getStatus()) ? OrderStatus.OPEN : OrderStatus.FAILED;
            String reason = OrderStatus.FAILED.equals(next) ? event.getReason() : "Stock validated by inventory-service";

            order.setStatus(next);
            order.setUpdatedAt(LocalDateTime.now());
            orderRepository.save(order);

            historyRepository.save(OrderStatusHistory.of(order.getId(), prev, next, reason));
            log.info("Order {} transitioned {} -> {}", order.getId(), prev, next);
        });
    }
}
