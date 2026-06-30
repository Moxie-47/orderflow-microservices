package com.orderflow.notification.service;

import com.orderflow.notification.dto.OrderEvent;
import com.orderflow.notification.model.Notification;
import com.orderflow.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final SseRegistry sseRegistry;

    public void sendNotification(OrderEvent event) {
        String type;
        String message;

        switch (event.getStatus()) {
            case "SETTLED" -> {
                type = "ORDER_SETTLED";
                message = String.format("Your order for %s (qty: %d) has been settled. Total: ₹%.2f",
                        event.getProductName(), event.getQuantity(), event.getAmount());
            }
            case "CANCELLED" -> {
                type = "ORDER_CANCELLED";
                message = String.format("Your order for %s has been cancelled.",
                        event.getProductName());
            }
            case "CONFIRMED" -> {
                type = "ORDER_OPEN";
                message = String.format("Your order for %s (qty: %d) is now OPEN and awaiting settlement.",
                        event.getProductName(), event.getQuantity());
            }
            default -> {
                type = "ORDER_FAILED";
                message = String.format("Your order for %s failed. Reason: %s",
                        event.getProductName(), event.getReason());
            }
        }

        Notification notification = new Notification();
        notification.setOrderId(event.getOrderId());
        notification.setUserId(event.getUserId());
        notification.setType(type);
        notification.setMessage(message);
        notificationRepository.save(notification);

        // Push immediately to any connected SSE client
        sseRegistry.push(event.getUserId(), type, notification);

        log.info("[NOTIFICATION] {} -> {}: {}", type, event.getUserId(), message);
    }

    public List<Notification> getRecentNotifications() {
        return notificationRepository.findTop20ByOrderByCreatedAtDesc();
    }
}
