package com.bank.kyc.infrastructure.repository;

import com.bank.kyc.application.port.out.TaskRepository;
import com.bank.kyc.infrastructure.entity.KycTaskEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class JpaTaskRepositoryAdapter implements TaskRepository {

    private final SpringDataTaskRepository jpaRepository;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public JpaTaskRepositoryAdapter(SpringDataTaskRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public void enqueueTask(UUID caseId, String taskType, Map<String, Object> payload) {
        String payloadJson;
        try {
            payloadJson = MAPPER.writeValueAsString(payload);
        } catch (Exception e) {
            payloadJson = "{}";
        }

        KycTaskEntity entity = new KycTaskEntity(
            UUID.randomUUID(),
            caseId,
            taskType,
            "PENDING",
            payloadJson,
            0,
            5, // Max retries
            Instant.now(),
            Instant.now()
        );
        jpaRepository.save(entity);
    }
}
