package com.bank.kyc.infrastructure.scheduler;

import com.bank.kyc.infrastructure.entity.OutboxEventEntity;
import com.bank.kyc.infrastructure.repository.SpringDataOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private final SpringDataOutboxRepository outboxRepository;
    
    @Autowired(required = false)
    private KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(SpringDataOutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    @Scheduled(fixedDelay = 5000) // Poll every 5 seconds
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEventEntity> pending = outboxRepository.findUnpublished(PageRequest.of(0, 50));
        for (OutboxEventEntity event : pending) {
            try {
                if (kafkaTemplate != null) {
                    kafkaTemplate.send(event.getKafkaTopic(), event.getAggregateId().toString(), event.getPayload()).get();
                } else {
                    log.info("[Mock Kafka] Event sent - Topic: {}, Key: {}, Payload: {}", 
                        event.getKafkaTopic(), event.getAggregateId(), event.getPayload());
                }
                event.setPublishedAt(Instant.now());
                outboxRepository.save(event);
                log.info("Published outbox event {} of type {} to Kafka topic {}", 
                    event.getId(), event.getEventType(), event.getKafkaTopic());
            } catch (Exception e) {
                log.error("Failed to publish outbox event {} to Kafka: {}", event.getId(), e.getMessage());
            }
        }
    }
}
