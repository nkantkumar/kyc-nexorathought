package com.bank.kyc.infrastructure.repository;

import com.bank.kyc.infrastructure.entity.KycCaseEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataKycCaseRepository extends JpaRepository<KycCaseEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM KycCaseEntity c WHERE c.id = :id")
    Optional<KycCaseEntity> findByIdWithLock(@Param("id") UUID id);

    @Query("SELECT c FROM KycCaseEntity c WHERE c.tenantId = :tenantId AND c.status IN (com.bank.kyc.domain.model.KycStatus.PENDING_REVIEW, com.bank.kyc.domain.model.KycStatus.ESCALATED) ORDER BY c.slaDeadline ASC")
    List<KycCaseEntity> findPendingReview(@Param("tenantId") UUID tenantId, Pageable pageable);

    @Query("SELECT c FROM KycCaseEntity c WHERE c.status IN (com.bank.kyc.domain.model.KycStatus.PENDING_REVIEW, com.bank.kyc.domain.model.KycStatus.ESCALATED, com.bank.kyc.domain.model.KycStatus.CHECKS_IN_PROGRESS) AND c.slaDeadline <= :deadline")
    List<KycCaseEntity> findActiveCasesBeforeDeadline(@Param("deadline") Instant deadline);
}
