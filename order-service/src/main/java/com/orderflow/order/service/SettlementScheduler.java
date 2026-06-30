package com.orderflow.order.service;

import com.orderflow.order.dto.OrderEvent;
import com.orderflow.order.model.Order;
import com.orderflow.order.model.OrderStatus;
import com.orderflow.order.model.OrderStatusHistory;
import com.orderflow.order.repository.OrderRepository;
import com.orderflow.order.repository.OrderStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SettlementScheduler {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final OrderService orderService; // for writeOutbox

    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void processSettlement() {
        LocalDateTime now = LocalDateTime.now();

        List<Order> due = orderRepository.findByStatusAndSettlesAtBefore(OrderStatus.OPEN, now);
        for (Order order : due) {
            transition(order, OrderStatus.OPEN, OrderStatus.PENDING_SETTLEMENT, "Settlement date reached");
            log.info("Order {} -> PENDING_SETTLEMENT", order.getId());
        }

        List<Order> pending = orderRepository.findByStatus(OrderStatus.PENDING_SETTLEMENT);
        for (Order order : pending) {
            transition(order, OrderStatus.PENDING_SETTLEMENT, OrderStatus.SETTLED, "Settlement complete");

            // Write settled event to outbox (same transaction = atomic)
            orderService.writeOutbox("order.settled", order.getId().toString(), new OrderEvent(
                    order.getId(), order.getUserId(), order.getProductId(),
                    order.getProductName(), order.getQuantity(), order.getAmount(), "SETTLED", null));
            log.info("Order {} -> SETTLED (outbox written)", order.getId());
        }
    }

    private void transition(Order order, OrderStatus from, OrderStatus to, String reason) {
        order.setStatus(to);
        order.setUpdatedAt(LocalDateTime.now());
        orderRepository.save(order);
        historyRepository.save(OrderStatusHistory.of(order.getId(), from, to, reason));
    }
}
