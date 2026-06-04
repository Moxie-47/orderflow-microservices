package com.orderflow.order.kafka;

import com.orderflow.order.dto.OrderEvent;
import com.orderflow.order.model.OrderStatus;
import com.orderflow.order.repository.OrderRepository;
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

    @KafkaListener(topics = {"order.confirmed", "order.failed"}, groupId = "order-service-group")
    @Transactional
    public void handleOrderResult(OrderEvent event) {
        orderRepository.findById(UUID.fromString(event.getOrderId().toString())).ifPresent(order -> {
            OrderStatus newStatus = "CONFIRMED".equals(event.getStatus()) ? OrderStatus.CONFIRMED : OrderStatus.FAILED;
            order.setStatus(newStatus);
            order.setUpdatedAt(LocalDateTime.now());
            orderRepository.save(order);
            log.info("Order {} updated to {}", order.getId(), newStatus);
        });
    }
}
