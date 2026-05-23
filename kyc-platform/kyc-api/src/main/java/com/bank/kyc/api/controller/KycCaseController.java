package com.bank.kyc.api.controller;

import com.bank.kyc.api.dto.CreateKycCaseRequest;
import com.bank.kyc.api.dto.DecisionRequest;
import com.bank.kyc.api.dto.KycCaseResponse;
import com.bank.kyc.api.service.IdempotencyService;
import com.bank.kyc.application.port.out.KycCaseRepository;
import com.bank.kyc.application.service.KycCaseService;
import com.bank.kyc.domain.model.KycCase;
import com.bank.kyc.domain.model.KycEvent;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/v1/kyc/cases")
public class KycCaseController {

    private final KycCaseService caseService;
    private final KycCaseRepository caseRepository;
    private final IdempotencyService idempotencyService;

    public KycCaseController(KycCaseService caseService,
                              KycCaseRepository caseRepository,
                              IdempotencyService idempotencyService) {
        this.caseService = caseService;
        this.caseRepository = caseRepository;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    public ResponseEntity<KycCaseResponse> createCase(
            @RequestBody @Valid CreateKycCaseRequest req,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

        return idempotencyService.executeOnce(idempotencyKey, () -> {
            KycCase created = caseService.createCase(req.customerId(), req.tenantId());
            return ResponseEntity.status(HttpStatus.CREATED).body(KycCaseResponse.from(created));
        });
    }

    @GetMapping("/{id}")
    public ResponseEntity<KycCaseResponse> getCase(@PathVariable("id") UUID id) {
        return caseRepository.findById(id)
            .map(KycCaseResponse::from)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/review-queue")
    public ResponseEntity<List<KycCaseResponse>> getReviewQueue(
            @RequestParam("tenantId") UUID tenantId,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {

        // sorted by SLA deadline ASC in repository
        List<KycCase> cases = caseRepository.findPendingReview(tenantId, offset, limit);
        List<KycCaseResponse> response = cases.stream()
            .map(KycCaseResponse::from)
            .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/decision")
    public ResponseEntity<KycCaseResponse> submitDecision(
            @PathVariable("id") UUID id,
            @RequestBody @Valid DecisionRequest req,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

        return idempotencyService.executeOnce(idempotencyKey, () -> {
            KycEvent event = switch (req.decision().toUpperCase()) {
                case "APPROVED" -> KycEvent.OFFICER_APPROVED;
                case "REJECTED" -> KycEvent.OFFICER_REJECTED;
                case "ESCALATED" -> KycEvent.OFFICER_ESCALATED;
                default -> throw new IllegalArgumentException("Unknown decision: " + req.decision());
            };

            KycCase updated = caseService.applyEvent(
                id,
                event,
                "OFFICER_1", // In production, resolved from Spring Security context
                req.reason(),
                null
            );
            return ResponseEntity.ok(KycCaseResponse.from(updated));
        });
    }

    @PostMapping("/{id}/upload-docs-simulate")
    public ResponseEntity<KycCaseResponse> uploadDocumentsSimulation(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

        return idempotencyService.executeOnce(idempotencyKey, () -> {
            KycCase updated = caseService.applyEvent(
                id,
                KycEvent.DOCUMENTS_UPLOADED,
                "CUSTOMER",
                "Documents uploaded via mobile app simulation.",
                null
            );
            return ResponseEntity.ok(KycCaseResponse.from(updated));
        });
    }
}
