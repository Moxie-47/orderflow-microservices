package com.orderflow.notification.kafka;

import com.orderflow.notification.dto.OrderEvent;
import com.orderflow.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationConsumer {

    private final NotificationService notificationService;

    @KafkaListener(
        topics = {"order.confirmed", "order.failed", "order.settled", "order.cancelled"},
        groupId = "notification-service-group"
    )
    public void handleOrderEvent(OrderEvent event) {
        log.info("Received {} for orderId={}", event.getStatus(), event.getOrderId());
        notificationService.sendNotification(event);
    }
}
