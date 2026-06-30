package com.orderflow.notification.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds one active SSE connection per userId.
 * When a notification arrives from Kafka, we look up the emitter and push instantly.
 * If the client disconnects, the emitter is removed on the next send attempt.
 */
@Slf4j
@Service
public class SseRegistry {

    private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(String userId) {
        // 5-minute timeout; client should reconnect automatically via EventSource
        SseEmitter emitter = new SseEmitter(300_000L);
        emitters.put(userId, emitter);
        emitter.onCompletion(() -> emitters.remove(userId));
        emitter.onTimeout(() -> emitters.remove(userId));
        emitter.onError(e -> emitters.remove(userId));
        log.info("SSE subscribed: userId={}", userId);
        return emitter;
    }

    public void push(String userId, String eventType, Object data) {
        SseEmitter emitter = emitters.get(userId);
        if (emitter == null) return;
        try {
            emitter.send(SseEmitter.event().name(eventType).data(data));
        } catch (IOException e) {
            emitters.remove(userId);
            log.debug("SSE push failed for userId={}, removed emitter", userId);
        }
    }
}
