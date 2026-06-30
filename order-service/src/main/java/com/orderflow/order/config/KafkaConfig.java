package com.orderflow.order.config;

import com.orderflow.order.dto.OrderEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

@Configuration
public class KafkaConfig {

    @Bean public NewTopic orderCreatedTopic()   { return TopicBuilder.name("order.created").partitions(3).replicas(1).build(); }
    @Bean public NewTopic orderConfirmedTopic() { return TopicBuilder.name("order.confirmed").partitions(3).replicas(1).build(); }
    @Bean public NewTopic orderFailedTopic()    { return TopicBuilder.name("order.failed").partitions(3).replicas(1).build(); }
    @Bean public NewTopic orderSettledTopic()   { return TopicBuilder.name("order.settled").partitions(3).replicas(1).build(); }
    @Bean public NewTopic orderCancelledTopic() { return TopicBuilder.name("order.cancelled").partitions(3).replicas(1).build(); }

    @Bean
    public DefaultErrorHandler errorHandler(KafkaTemplate<String, OrderEvent> kafkaTemplate) {
        var recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate);
        var backoff = new ExponentialBackOff(1000L, 2.0);
        backoff.setMaxAttempts(3);
        var handler = new DefaultErrorHandler(recoverer, backoff);
        handler.addNotRetryableExceptions(IllegalArgumentException.class);
        return handler;
    }
}
