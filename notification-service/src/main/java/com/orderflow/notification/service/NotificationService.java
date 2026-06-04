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

    public void sendNotification(OrderEvent event) {
        boolean confirmed = "CONFIRMED".equals(event.getStatus());
        String type = confirmed ? "ORDER_CONFIRMED" : "ORDER_FAILED";
        String message = confirmed
                ? String.format("Your order for %s (qty: %d) has been confirmed. Total: ₹%.2f",
                    event.getProductName(), event.getQuantity(), event.getAmount())
                : String.format("Your order for %s failed. Reason: %s",
                    event.getProductName(), event.getReason());

        Notification notification = new Notification();
        notification.setOrderId(event.getOrderId());
        notification.setUserId(event.getUserId());
        notification.setType(type);
        notification.setMessage(message);
        notificationRepository.save(notification);

        log.info("[NOTIFICATION] {} → {}: {}", type, event.getUserId(), message);
    }

    public List<Notification> getRecentNotifications() {
        return notificationRepository.findTop20ByOrderByCreatedAtDesc();
    }
}
