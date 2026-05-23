package com.bank.kyc.api.dto;

import com.bank.kyc.domain.model.KycCase;
import java.time.Instant;
import java.util.UUID;

public record KycCaseResponse(
    UUID id,
    UUID customerId,
    String status,
    double riskScore,
    String riskBand,
    Instant slaDeadline,
    UUID tenantId,
    Instant createdAt
) {
    public static KycCaseResponse from(KycCase kycCase) {
        return new KycCaseResponse(
            kycCase.id(),
            kycCase.customerId(),
            kycCase.status().name(),
            kycCase.riskScore().value().doubleValue(),
            kycCase.riskScore().band().name(),
            kycCase.slaDeadline(),
            kycCase.tenantId(),
            kycCase.createdAt()
        );
    }
}
