package com.bank.kyc.domain.model;

import java.time.Instant;
import java.util.UUID;

public record KycCase(
    UUID id,
    UUID customerId,
    KycStatus status,
    RiskScore riskScore,
    UUID assignedTo,
    Instant slaDeadline,
    String rejectionReason,
    UUID tenantId,
    Instant createdAt,
    Instant updatedAt,
    int version
) {
    public boolean requiresHumanReview() {
        return status == KycStatus.PENDING_REVIEW || status == KycStatus.ESCALATED;
    }

    public boolean isTerminal() {
        return status.isTerminal();
    }
}
