package com.orderflow.notification.controller;

import com.orderflow.notification.model.Notification;
import com.orderflow.notification.service.NotificationService;
import com.orderflow.notification.service.SseRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class NotificationController {

    private final NotificationService notificationService;
    private final SseRegistry sseRegistry;

    /** Polling endpoint — returns the latest 20 notifications. */
    @GetMapping
    public ResponseEntity<List<Notification>> getRecentNotifications() {
        return ResponseEntity.ok(notificationService.getRecentNotifications());
    }

    /**
     * SSE subscription endpoint.
     * Client: const es = new EventSource('/api/notifications/stream?userId=user-1');
     * Server pushes events named after notification type (ORDER_SETTLED, ORDER_CANCELLED, etc.)
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe(@RequestParam String userId) {
        return sseRegistry.subscribe(userId);
    }
}
