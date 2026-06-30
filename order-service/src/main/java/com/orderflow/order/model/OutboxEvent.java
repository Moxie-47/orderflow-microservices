package com.orderflow.order.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Outbox pattern: events are written here in the same @Transactional as the business change.
 * A relay (@Scheduled) reads unpublished rows and publishes them to Kafka, then marks them published.
 *
 * This eliminates the dual-write problem:
 *   Without outbox: save to DB + publish to Kafka = two operations that can diverge on crash.
 *   With outbox: save to DB + save outbox row = ONE atomic transaction. Relay always publishes eventually.
 */
@Entity
@Table(name = "outbox_events")
@Getter @Setter @NoArgsConstructor
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String topic;

    @Column(nullable = false)
    private String aggregateId;   // orderId — used as Kafka message key

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;       // JSON-serialised event

    @Column(nullable = false)
    private boolean published = false;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime publishedAt;

    public static OutboxEvent of(String topic, String aggregateId, String payload) {
        OutboxEvent e = new OutboxEvent();
        e.setTopic(topic);
        e.setAggregateId(aggregateId);
        e.setPayload(payload);
        return e;
    }
}
