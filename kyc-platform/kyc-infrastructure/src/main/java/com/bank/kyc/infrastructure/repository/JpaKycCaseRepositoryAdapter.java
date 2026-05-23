package com.bank.kyc.infrastructure.repository;

import com.bank.kyc.application.port.out.KycCaseRepository;
import com.bank.kyc.domain.model.KycCase;
import com.bank.kyc.infrastructure.entity.KycCaseEntity;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class JpaKycCaseRepositoryAdapter implements KycCaseRepository {

    private final SpringDataKycCaseRepository jpaRepository;

    public JpaKycCaseRepositoryAdapter(SpringDataKycCaseRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public KycCase save(KycCase kycCase) {
        KycCaseEntity entity = KycCaseEntity.fromDomain(kycCase);
        KycCaseEntity saved = jpaRepository.save(entity);
        return saved.toDomain();
    }

    @Override
    public Optional<KycCase> findById(UUID id) {
        return jpaRepository.findById(id).map(KycCaseEntity::toDomain);
    }

    @Override
    public Optional<KycCase> findByIdForUpdate(UUID id) {
        return jpaRepository.findByIdWithLock(id).map(KycCaseEntity::toDomain);
    }

    @Override
    public List<KycCase> findPendingReview(UUID tenantId, int offset, int limit) {
        int page = offset / limit;
        return jpaRepository.findPendingReview(tenantId, PageRequest.of(page, limit))
            .stream()
            .map(KycCaseEntity::toDomain)
            .collect(Collectors.toList());
    }
}
