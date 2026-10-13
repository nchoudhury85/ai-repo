package com.example.dashboardservice.event;

import com.example.dashboardservice.model.Transaction;
import com.example.dashboardservice.repository.TransactionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TransactionEventListener {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventListener.class);

    private final TransactionRepository transactionRepository;
    private final ObjectMapper objectMapper;

    public TransactionEventListener(TransactionRepository transactionRepository, ObjectMapper objectMapper) {
        this.transactionRepository = transactionRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${app.kafka.topics.transaction-events}", groupId = "${spring.kafka.consumer.group-id}")
    @Transactional
    public void onMessage(String payload) {
        TransactionEvent event;
        try {
            event = objectMapper.readValue(payload, TransactionEvent.class);
        } catch (Exception ex) {
            log.error("Failed to parse transaction.events payload, skipping: {}", payload, ex);
            return;
        }

        switch (event.action()) {
            case "CREATED", "UPDATED" -> upsert(event);
            case "DELETED" -> {
                transactionRepository.deleteBySourceTransactionId(event.sourceTransactionId());
                log.info("Removed transaction {} following a DELETED event", event.sourceTransactionId());
            }
            default -> log.warn("Unknown transaction.events action '{}', ignoring", event.action());
        }
    }

    private void upsert(TransactionEvent event) {
        // Keyed by sourceTransactionId, not a running total: this means an UPDATED event just
        // overwrites the amount/date on the existing row, so the aggregate SUM() is always
        // correct no matter how many times a record was corrected — no delta arithmetic that
        // could drift if an event were ever processed twice or out of order.
        Transaction transaction = transactionRepository.findBySourceTransactionId(event.sourceTransactionId())
                .orElseGet(() -> Transaction.builder()
                        .sourceTransactionId(event.sourceTransactionId())
                        .userId(event.userId())
                        .build());

        transaction.setAmount(event.amount());
        transaction.setOccurredAt(event.occurredAt());

        transactionRepository.save(transaction);
    }
}
