package com.bank.kyc.infrastructure.repository;

import com.bank.kyc.infrastructure.entity.KycTaskEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SpringDataTaskRepository extends JpaRepository<KycTaskEntity, UUID> {

    @Query("SELECT t FROM KycTaskEntity t WHERE t.status = 'PENDING' AND t.nextRetryAt <= :now ORDER BY t.createdAt ASC")
    List<KycTaskEntity> findPendingTasks(@Param("now") Instant now, Pageable pageable);
}
