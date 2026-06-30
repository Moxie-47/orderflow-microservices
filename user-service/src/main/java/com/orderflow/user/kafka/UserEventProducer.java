package com.orderflow.user.kafka;

import com.orderflow.user.dto.UserEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventProducer {

    private static final String TOPIC = "user.registered";
    private final KafkaTemplate<String, UserEvent> kafkaTemplate;

    public void publishUserRegistered(UserEvent event) {
        try {
            kafkaTemplate.send(TOPIC, event.getUserId().toString(), event);
            log.info("Published user.registered for userId={}", event.getUserId());
        } catch (Exception e) {
            log.error("Failed to publish user.registered for userId={}: {}", event.getUserId(), e.getMessage());
        }
    }
}
