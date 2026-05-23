package com.bank.kyc.infrastructure.scheduler;

import com.bank.kyc.application.port.out.OutboxRepository;
import com.bank.kyc.application.service.KycCaseService;
import com.bank.kyc.domain.model.KycEvent;
import com.bank.kyc.infrastructure.entity.KycCaseEntity;
import com.bank.kyc.infrastructure.repository.SpringDataKycCaseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Component
public class SlaBreachScheduler {

    private static final Logger log = LoggerFactory.getLogger(SlaBreachScheduler.class);
    private final SpringDataKycCaseRepository caseRepository;
    private final KycCaseService caseService;
    private final OutboxRepository outboxRepository;

    public SlaBreachScheduler(SpringDataKycCaseRepository caseRepository,
                               KycCaseService caseService,
                               OutboxRepository outboxRepository) {
        this.caseRepository = caseRepository;
        this.caseService = caseService;
        this.outboxRepository = outboxRepository;
    }

    @Scheduled(fixedDelay = 10000) // Run every 10 seconds
    @Transactional
    public void monitorSlaDeadlines() {
        Instant now = Instant.now();
        
        // 1. Scan for breached cases (deadline passed, not terminal yet)
        List<KycCaseEntity> breachedEntities = caseRepository.findActiveCasesBeforeDeadline(now);
        for (KycCaseEntity entity : breachedEntities) {
            log.warn("SLA Deadline breached for case {}. Current status: {}. Auto-expiring case.", entity.getId(), entity.getStatus());
            try {
                caseService.applyEvent(entity.getId(), KycEvent.SLA_EXPIRED, "SYSTEM", "SLA deadline breached. Auto-expired.", null);
                
                // Publish Kafka alert via transactional outbox
                outboxRepository.saveEvent(
                    "kyc.case.sla.breached",
                    entity.getId(),
                    "SLA_BREACHED",
                    Map.of("caseId", entity.getId().toString(), "slaDeadline", entity.getSlaDeadline().toString())
                );
            } catch (Exception e) {
                log.error("Failed to apply SLA_EXPIRED event for case {}: {}", entity.getId(), e.getMessage());
            }
        }

        // 2. Scan for cases near breach (deadline within next 2 hours)
        Instant warningWindow = now.plus(2, ChronoUnit.HOURS);
        List<KycCaseEntity> nearBreachEntities = caseRepository.findActiveCasesBeforeDeadline(warningWindow);
        for (KycCaseEntity entity : nearBreachEntities) {
            // Avoid flagging already expired ones
            if (entity.getSlaDeadline().isAfter(now)) {
                log.warn("SLA Deadline approaching for case {}. SLA Deadline: {}. Current status: {}", 
                    entity.getId(), entity.getSlaDeadline(), entity.getStatus());

                // Publish warning alert to Kafka outbox
                outboxRepository.saveEvent(
                    "kyc.case.sla.warning",
                    entity.getId(),
                    "SLA_WARNING",
                    Map.of(
                        "caseId", entity.getId().toString(),
                        "slaDeadline", entity.getSlaDeadline().toString(),
                        "status", entity.getStatus().name()
                    )
                );
            }
        }
    }
}
