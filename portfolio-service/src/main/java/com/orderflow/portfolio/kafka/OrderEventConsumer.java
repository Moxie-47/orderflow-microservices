package com.orderflow.portfolio.kafka;

import com.orderflow.portfolio.dto.OrderEvent;
import com.orderflow.portfolio.service.PortfolioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventConsumer {

    private final PortfolioService portfolioService;

    /** Order confirmed by inventory → reserve funds in wallet. */
    @KafkaListener(topics = "order.confirmed", groupId = "portfolio-service-group")
    public void handleOrderConfirmed(OrderEvent event) {
        log.info("order.confirmed orderId={} amount={}", event.getOrderId(), event.getAmount());
        portfolioService.reserveFunds(event);
    }

    /** Order cancelled → release reserved funds. */
    @KafkaListener(topics = "order.cancelled", groupId = "portfolio-service-group")
    public void handleOrderCancelled(OrderEvent event) {
        log.info("order.cancelled orderId={}", event.getOrderId());
        portfolioService.releaseFunds(event);
    }

    /** Order settled → move reserved funds to actual deduction + update holdings. */
    @KafkaListener(topics = "order.settled", groupId = "portfolio-service-group")
    public void handleOrderSettled(OrderEvent event) {
        log.info("order.settled orderId={} amount={}", event.getOrderId(), event.getAmount());
        portfolioService.processSettledOrder(event);
    }
}
