package com.bank.kyc.application.service;

import com.bank.kyc.application.port.out.KycCaseRepository;
import com.bank.kyc.application.port.out.OutboxRepository;
import com.bank.kyc.application.port.out.TaskRepository;
import com.bank.kyc.domain.model.*;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.statemachine.support.DefaultStateMachineContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

@Service
public class KycCaseService {

    private final KycCaseRepository caseRepository;
    private final OutboxRepository outboxRepository;
    private final TaskRepository taskRepository;
    private final StateMachineFactory<KycStatus, KycEvent> smFactory;

    public KycCaseService(KycCaseRepository caseRepository,
                          OutboxRepository outboxRepository,
                          TaskRepository taskRepository,
                          StateMachineFactory<KycStatus, KycEvent> smFactory) {
        this.caseRepository = caseRepository;
        this.outboxRepository = outboxRepository;
        this.taskRepository = taskRepository;
        this.smFactory = smFactory;
    }

    @Transactional
    public KycCase createCase(UUID customerId, UUID tenantId) {
        Instant now = Instant.now();
        Instant slaDeadline = now.plus(24, ChronoUnit.HOURS); // Default 24h SLA

        KycCase kycCase = new KycCase(
            UUID.randomUUID(),
            customerId,
            KycStatus.SUBMITTED,
            new RiskScore(BigDecimal.ZERO, RiskBand.LOW, false, false, Collections.emptyList(), now),
            null,
            slaDeadline,
            null,
            tenantId,
            now,
            now,
            1
        );

        KycCase saved = caseRepository.save(kycCase);

        // Transactional Outbox event
        outboxRepository.saveEvent(
            "kyc.case.created",
            saved.id(),
            "CASE_CREATED",
            Map.of("customerId", customerId.toString(), "tenantId", tenantId.toString())
        );

        return saved;
    }

    @Transactional
    public KycCase applyEvent(UUID caseId, KycEvent event, String triggeredBy, String reason, Map<String, Object> metadata) {
        // Load with lock
        KycCase kycCase = caseRepository.findByIdForUpdate(caseId)
            .orElseThrow(() -> new IllegalArgumentException("Case not found: " + caseId));

        // Rehydrate state machine
        StateMachine<KycStatus, KycEvent> sm = smFactory.getStateMachine(caseId);
        sm.stopReactively().block();
        sm.getStateMachineAccessor()
            .doWithAllRegions(accessor -> accessor.resetStateMachine(
                new DefaultStateMachineContext<>(kycCase.status(), null, null, null)
            ));
        sm.startReactively().block();

        // Feed metadata into state machine variables if present
        if (metadata != null) {
            sm.getExtendedState().getVariables().putAll(metadata);
        }

        // Apply event
        boolean accepted = sm.sendEvent(event);
        if (!accepted) {
            throw new IllegalStateException("Invalid event " + event + " for status " + kycCase.status());
        }

        KycStatus newStatus = sm.getState().getId();

        // Update KycCase details (version increment for optimistic locking)
        RiskScore riskScore = kycCase.riskScore();
        if (metadata != null && metadata.containsKey("riskScore")) {
            riskScore = (RiskScore) metadata.get("riskScore");
        }

        UUID assignedTo = kycCase.assignedTo();
        if (metadata != null && metadata.containsKey("assignedTo")) {
            assignedTo = (UUID) metadata.get("assignedTo");
        }

        String rejectionReason = kycCase.rejectionReason();
        if (metadata != null && metadata.containsKey("rejectionReason")) {
            rejectionReason = (String) metadata.get("rejectionReason");
        }

        KycCase updatedCase = new KycCase(
            kycCase.id(),
            kycCase.customerId(),
            newStatus,
            riskScore,
            assignedTo,
            kycCase.slaDeadline(),
            rejectionReason,
            kycCase.tenantId(),
            kycCase.createdAt(),
            Instant.now(),
            kycCase.version()
        );

        KycCase saved = caseRepository.save(updatedCase);

        // Save transactional outbox event
        outboxRepository.saveEvent(
            "kyc.case.transitioned",
            saved.id(),
            "CASE_TRANSITIONED",
            Map.of("fromStatus", kycCase.status().name(), "toStatus", newStatus.name(), "event", event.name(), "triggeredBy", triggeredBy)
        );

        // Enqueue next background jobs depending on state
        if (newStatus == KycStatus.DOCUMENTS_RECEIVED) {
            taskRepository.enqueueTask(saved.id(), "OCR", Map.of("caseId", saved.id().toString()));
        } else if (newStatus == KycStatus.CHECKS_IN_PROGRESS) {
            taskRepository.enqueueTask(saved.id(), "CHECKS", Map.of("caseId", saved.id().toString()));
        }

        return saved;
    }
}
