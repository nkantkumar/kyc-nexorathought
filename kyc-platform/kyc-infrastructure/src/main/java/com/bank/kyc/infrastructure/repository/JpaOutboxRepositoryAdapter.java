package com.bank.kyc.infrastructure.repository;

import com.bank.kyc.application.port.out.OutboxRepository;
import com.bank.kyc.infrastructure.entity.OutboxEventEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class JpaOutboxRepositoryAdapter implements OutboxRepository {

    private final SpringDataOutboxRepository jpaRepository;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public JpaOutboxRepositoryAdapter(SpringDataOutboxRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public void saveEvent(String topic, UUID aggregateId, String eventType, Map<String, Object> payload) {
        String payloadJson;
        try {
            payloadJson = MAPPER.writeValueAsString(payload);
        } catch (Exception e) {
            payloadJson = "{}";
        }

        OutboxEventEntity entity = new OutboxEventEntity(
            UUID.randomUUID(),
            aggregateId,
            eventType,
            payloadJson,
            topic,
            Instant.now()
        );
        jpaRepository.save(entity);
    }
}
