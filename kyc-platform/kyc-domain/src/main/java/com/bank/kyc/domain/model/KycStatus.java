package com.bank.kyc.domain.model;

public enum KycStatus {
    SUBMITTED,
    DOCUMENTS_RECEIVED,
    CHECKS_IN_PROGRESS,
    PENDING_REVIEW,
    ESCALATED,
    AUTO_APPROVED,
    APPROVED,
    REJECTED,
    WITHDRAWN,
    EXPIRED;

    public boolean isTerminal() {
        return switch (this) {
            case APPROVED, AUTO_APPROVED, REJECTED, WITHDRAWN, EXPIRED -> true;
            default -> false;
        };
    }

    public boolean isAwaitingHuman() {
        return this == PENDING_REVIEW || this == ESCALATED;
    }
}
