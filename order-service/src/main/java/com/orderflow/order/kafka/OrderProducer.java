package com.orderflow.order.kafka;

import com.orderflow.order.dto.OrderEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderProducer {

    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;

    public void publishOrderCreated(OrderEvent event) {
        kafkaTemplate.send("order.created", event.getOrderId().toString(), event);
        log.info("Published order.created for orderId={}", event.getOrderId());
    }

    public void publishOrderSettled(OrderEvent event) {
        kafkaTemplate.send("order.settled", event.getOrderId().toString(), event);
        log.info("Published order.settled for orderId={}", event.getOrderId());
    }

    public void publishOrderCancelled(OrderEvent event) {
        kafkaTemplate.send("order.cancelled", event.getOrderId().toString(), event);
        log.info("Published order.cancelled for orderId={}", event.getOrderId());
    }
}
