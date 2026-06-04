package com.orderflow.inventory.kafka;

import com.orderflow.inventory.dto.OrderEvent;
import com.orderflow.inventory.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventConsumer {

    private final InventoryService inventoryService;

    @KafkaListener(topics = "order.created", groupId = "inventory-service-group")
    public void handleOrderCreated(OrderEvent event) {
        log.info("Received order.created for orderId={}, productId={}, qty={}",
                event.getOrderId(), event.getProductId(), event.getQuantity());
        inventoryService.processOrder(event);
    }
}
