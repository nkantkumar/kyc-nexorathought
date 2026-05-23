package com.bank.kyc.infrastructure.scheduler;

import com.bank.kyc.application.service.KycCaseService;
import com.bank.kyc.domain.model.KycEvent;
import com.bank.kyc.domain.model.RiskBand;
import com.bank.kyc.domain.model.RiskScore;
import com.bank.kyc.infrastructure.entity.KycTaskEntity;
import com.bank.kyc.infrastructure.repository.SpringDataTaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Component
public class TaskRetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(TaskRetryScheduler.class);
    private final SpringDataTaskRepository taskRepository;
    private final KycCaseService caseService;

    public TaskRetryScheduler(SpringDataTaskRepository taskRepository, KycCaseService caseService) {
        this.taskRepository = taskRepository;
        this.caseService = caseService;
    }

    @Scheduled(fixedDelay = 5000) // Poll every 5 seconds
    @Transactional
    public void retryDueTasks() {
        List<KycTaskEntity> tasks = taskRepository.findPendingTasks(Instant.now(), PageRequest.of(0, 20));
        for (KycTaskEntity task : tasks) {
            try {
                executeTask(task);
                task.setStatus("COMPLETED");
                task.setCompletedAt(Instant.now());
            } catch (Exception e) {
                log.error("Error executing task {}: {}", task.getId(), e.getMessage());
                int retries = task.getRetryCount() + 1;
                task.setRetryCount(retries);
                if (retries >= task.getMaxRetries()) {
                    task.setStatus("FAILED");
                    task.setErrorDetail("Max retries exceeded. Permanent failure: " + e.getMessage());
                    escalatePermanentFailure(task, e.getMessage());
                } else {
                    long backoff = (long) Math.pow(2, retries) * 5; // backoff in seconds (e.g. 10s, 20s, 40s...)
                    task.setNextRetryAt(Instant.now().plus(backoff, ChronoUnit.SECONDS));
                    task.setErrorDetail(e.getMessage());
                }
            }
            taskRepository.save(task);
        }
    }

    private void executeTask(KycTaskEntity task) throws Exception {
        log.info("Processing task {} of type {} for case {}", task.getId(), task.getTaskType(), task.getCaseId());
        
        // Simulating processing logic
        if ("OCR".equalsIgnoreCase(task.getTaskType())) {
            // OCR logic simulation
            Thread.sleep(100); 
            caseService.applyEvent(task.getCaseId(), KycEvent.OCR_COMPLETE, "SYSTEM", "OCR processing completed successfully", null);
        } else if ("CHECKS".equalsIgnoreCase(task.getTaskType())) {
            // Checks/screening logic simulation
            Thread.sleep(100);
            
            // Generate a random risk score or use default for demonstration
            BigDecimal riskValue = new BigDecimal(String.valueOf(10 + (int)(Math.random() * 80))); // risk score between 10 and 90
            RiskBand band = RiskBand.from(riskValue);
            
            RiskScore score = new RiskScore(
                riskValue,
                band,
                riskValue.compareTo(new BigDecimal("75")) >= 0, // mock sanctions hit if risk is high
                false,
                Collections.emptyList(),
                Instant.now()
            );

            caseService.applyEvent(
                task.getCaseId(),
                KycEvent.CHECKS_COMPLETE,
                "SYSTEM",
                "Automated PEPS/Sanctions checking completed.",
                Map.of("riskScore", score)
            );
        } else {
            throw new IllegalArgumentException("Unknown task type: " + task.getTaskType());
        }
    }

    private void escalatePermanentFailure(KycTaskEntity task, String errorMessage) {
        log.error("Task {} failed permanently. Escalating case {} to human review.", task.getId(), task.getCaseId());
        try {
            KycEvent event = "OCR".equalsIgnoreCase(task.getTaskType()) ? KycEvent.OCR_FAILED : KycEvent.CHECKS_FAILED;
            caseService.applyEvent(
                task.getCaseId(), 
                event, 
                "SYSTEM", 
                "Escalated due to permanent async task failure: " + errorMessage, 
                null
            );
        } catch (Exception e) {
            log.error("Failed to escalate case {}: {}", task.getCaseId(), e.getMessage());
        }
    }
}
