package com.bank.kyc.api;

import com.bank.kyc.api.dto.CreateKycCaseRequest;
import com.bank.kyc.api.dto.KycCaseResponse;
import com.bank.kyc.application.port.out.KycCaseRepository;
import com.bank.kyc.domain.model.KycStatus;
import com.bank.kyc.infrastructure.entity.KycCaseEntity;
import com.bank.kyc.infrastructure.repository.SpringDataKycCaseRepository;
import com.bank.kyc.infrastructure.scheduler.SlaBreachScheduler;
import com.bank.kyc.infrastructure.scheduler.TaskRetryScheduler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.http.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class KycIntegrationTest {

    @Autowired
    private ServletWebServerApplicationContext webServerAppCtx;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private SpringDataKycCaseRepository jpaCaseRepository;

    @Autowired
    private TaskRetryScheduler taskScheduler;

    @Autowired
    private SlaBreachScheduler slaScheduler;

    private String getBaseUrl() {
        return "http://localhost:" + webServerAppCtx.getWebServer().getPort();
    }

    @Test
    public void testFullKycJourneyAndSlaExpired() throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID tenantId = UUID.randomUUID();

        // 1. Submit Case
        CreateKycCaseRequest submitReq = new CreateKycCaseRequest(customerId, tenantId);
        HttpHeaders headers = new HttpHeaders();
        headers.set("Idempotency-Key", UUID.randomUUID().toString());
        HttpEntity<CreateKycCaseRequest> entity = new HttpEntity<>(submitReq, headers);

        ResponseEntity<KycCaseResponse> submitResp = restTemplate.postForEntity(
            getBaseUrl() + "/v1/kyc/cases",
            entity,
            KycCaseResponse.class
        );

        assertThat(submitResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        KycCaseResponse case1 = submitResp.getBody();
        assertThat(case1).isNotNull();
        assertThat(case1.status()).isEqualTo("SUBMITTED");
        assertThat(case1.slaDeadline()).isAfter(Instant.now());

        UUID caseId = case1.id();

        // 2. Upload Document Simulation
        headers.set("Idempotency-Key", UUID.randomUUID().toString());
        HttpEntity<Void> uploadEntity = new HttpEntity<>(headers);
        ResponseEntity<KycCaseResponse> uploadResp = restTemplate.postForEntity(
            getBaseUrl() + "/v1/kyc/cases/" + caseId + "/upload-docs-simulate",
            uploadEntity,
            KycCaseResponse.class
        );
        assertThat(uploadResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(uploadResp.getBody().status()).isEqualTo("DOCUMENTS_RECEIVED");

        // 3. Trigger Task Scheduler for OCR
        taskScheduler.retryDueTasks();

        // Check if status is updated to CHECKS_IN_PROGRESS
        ResponseEntity<KycCaseResponse> checkProgressResp = restTemplate.getForEntity(
            getBaseUrl() + "/v1/kyc/cases/" + caseId,
            KycCaseResponse.class
        );
        assertThat(checkProgressResp.getBody().status()).isEqualTo("CHECKS_IN_PROGRESS");

        // 4. Trigger Task Scheduler for CHECKS (sanctions/PEPs screening)
        taskScheduler.retryDueTasks();

        // Check status updated to PENDING_REVIEW or AUTO_APPROVED
        ResponseEntity<KycCaseResponse> checksDoneResp = restTemplate.getForEntity(
            getBaseUrl() + "/v1/kyc/cases/" + caseId,
            KycCaseResponse.class
        );
        String finalStatus = checksDoneResp.getBody().status();
        assertThat(finalStatus).isIn("PENDING_REVIEW", "AUTO_APPROVED", "REJECTED");

        // 5. Test SLA warning / breach logic
        // Simulate a breached SLA by setting slaDeadline to the past in DB
        KycCaseEntity caseEntity = jpaCaseRepository.findById(caseId).orElseThrow();
        // Set to PENDING_REVIEW if it auto-approved, so we can test SLA breach transition
        caseEntity.setStatus(KycStatus.PENDING_REVIEW);
        caseEntity.setSlaDeadline(Instant.now().minus(1, ChronoUnit.HOURS));
        jpaCaseRepository.save(caseEntity);

        // Run SLA monitor
        slaScheduler.monitorSlaDeadlines();

        // Check that the case has transitioned to EXPIRED due to SLA breach
        ResponseEntity<KycCaseResponse> expiredCaseResp = restTemplate.getForEntity(
            getBaseUrl() + "/v1/kyc/cases/" + caseId,
            KycCaseResponse.class
        );
        assertThat(expiredCaseResp.getBody().status()).isEqualTo("EXPIRED");
    }
}
