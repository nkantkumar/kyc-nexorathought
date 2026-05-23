package com.bank.kyc.application.port.out;

import com.bank.kyc.domain.model.KycCase;
import java.util.Optional;
import java.util.UUID;
import java.util.List;

public interface KycCaseRepository {
    KycCase save(KycCase kycCase);
    Optional<KycCase> findById(UUID id);
    Optional<KycCase> findByIdForUpdate(UUID id);
    List<KycCase> findPendingReview(UUID tenantId, int offset, int limit);
}
