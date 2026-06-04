package com.orderflow.inventory.kafka;

import com.orderflow.inventory.dto.OrderEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryEventProducer {

    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;

    public void publishConfirmed(OrderEvent event) {
        event.setStatus("CONFIRMED");
        kafkaTemplate.send("order.confirmed", event.getOrderId().toString(), event);
        log.info("Published order.confirmed for orderId={}", event.getOrderId());
    }

    public void publishFailed(OrderEvent event, String reason) {
        event.setStatus("FAILED");
        event.setReason(reason);
        kafkaTemplate.send("order.failed", event.getOrderId().toString(), event);
        log.warn("Published order.failed for orderId={}, reason={}", event.getOrderId(), reason);
    }
}
