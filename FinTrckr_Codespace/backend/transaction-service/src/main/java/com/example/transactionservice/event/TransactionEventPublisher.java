package com.example.transactionservice.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class TransactionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String topic;

    public TransactionEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                      @Value("${app.kafka.topics.transaction-events}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    public void publish(TransactionEvent event) {
        // Keyed by userId — keeps one user's CREATED/UPDATED/DELETED events in order even if
        // this topic is ever partitioned, which matters here: an UPDATED arriving before its
        // CREATED would make the consumer's upsert logic create a row with stale data.
        kafkaTemplate.send(topic, event.userId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish transaction.events ({}) for userId={}",
                                event.action(), event.userId(), ex);
                    }
                });
    }
}
