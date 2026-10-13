package com.example.authservice.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class UserEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String userRegisteredTopic;

    public UserEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                               @Value("${app.kafka.topics.user-registered}") String userRegisteredTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.userRegisteredTopic = userRegisteredTopic;
    }

    public void publishUserRegistered(UserRegisteredEvent event) {
        // Keyed by userId so any future partitioning keeps one user's events ordered.
        kafkaTemplate.send(userRegisteredTopic, event.userId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        // Don't fail registration if the event bus hiccups — log and move on.
                        // Dashboard's user count will just be briefly stale; add a reconciliation
                        // job later if that gap ever matters in practice.
                        log.error("Failed to publish user.registered for userId={}", event.userId(), ex);
                    }
                });
    }
}
