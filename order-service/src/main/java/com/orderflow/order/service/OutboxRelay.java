package com.orderflow.order.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.order.dto.OrderEvent;
import com.orderflow.order.model.OutboxEvent;
import com.orderflow.order.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Reads unpublished outbox rows and forwards them to Kafka.
 * Runs every 5 seconds — ensures at-least-once delivery even after a crash.
 *
 * The UNIQUE constraint on idempotencyKey (order-side) and idempotency in Kafka
 * consumers (e.g., portfolio-service) together provide exactly-once semantics.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelay {

    private final OutboxEventRepository outboxRepository;
    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 5_000)
    @Transactional
    public void relay() {
        var unpublished = outboxRepository.findByPublishedFalseOrderByCreatedAtAsc();
        for (OutboxEvent event : unpublished) {
            try {
                OrderEvent orderEvent = objectMapper.readValue(event.getPayload(), OrderEvent.class);
                kafkaTemplate.send(event.getTopic(), event.getAggregateId(), orderEvent).get();
                event.setPublished(true);
                event.setPublishedAt(LocalDateTime.now());
                outboxRepository.save(event);
                log.debug("Outbox relay: published {} -> {}", event.getTopic(), event.getAggregateId());
            } catch (Exception e) {
                log.error("Outbox relay failed for event {}: {}", event.getId(), e.getMessage());
            }
        }
    }
}
