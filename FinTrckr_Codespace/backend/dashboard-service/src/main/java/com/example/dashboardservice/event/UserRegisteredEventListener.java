package com.example.dashboardservice.event;

import com.example.dashboardservice.model.UserProfile;
import com.example.dashboardservice.repository.UserProfileRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class UserRegisteredEventListener {

    private static final Logger log = LoggerFactory.getLogger(UserRegisteredEventListener.class);

    private final UserProfileRepository userProfileRepository;
    private final ObjectMapper objectMapper;

    public UserRegisteredEventListener(UserProfileRepository userProfileRepository, ObjectMapper objectMapper) {
        this.userProfileRepository = userProfileRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${app.kafka.topics.user-registered}", groupId = "${spring.kafka.consumer.group-id}")
    public void onMessage(String payload) {
        UserRegisteredEvent event;
        try {
            event = objectMapper.readValue(payload, UserRegisteredEvent.class);
        } catch (Exception ex) {
            // A malformed message shouldn't take the whole consumer thread down — log it and
            // move on. Auto-commit acknowledges after this method returns, so this message
            // won't be retried; a dead-letter topic would be the production-grade follow-up.
            log.error("Failed to parse user.registered payload, skipping: {}", payload, ex);
            return;
        }

        if (userProfileRepository.existsById(event.userId())) {
            log.debug("UserProfile {} already exists, skipping duplicate event", event.userId());
            return;
        }

        userProfileRepository.save(UserProfile.builder()
                .id(event.userId())
                .email(event.email())
                .name(event.name())
                .registeredAt(event.registeredAt())
                .build());

        log.info("Provisioned UserProfile for new user {}", event.userId());
    }
}
