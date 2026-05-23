package com.bank.kyc.infrastructure.entity;

import com.bank.kyc.domain.model.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "kyc_cases")
public class KycCaseEntity {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private KycStatus status;

    @Column(name = "risk_score_value", precision = 5, scale = 2)
    private BigDecimal riskScoreValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_band")
    private RiskBand riskBand;

    @Column(name = "has_sanctions_hit")
    private boolean hasSanctionsHit;

    @Column(name = "has_pep_hit")
    private boolean hasPepHit;

    @Lob
    @Column(name = "factors_json")
    private String factorsJson;

    @Column(name = "assigned_to")
    private UUID assignedTo;

    @Column(name = "sla_deadline")
    private Instant slaDeadline;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private int version;

    public KycCaseEntity() {}

    public static KycCaseEntity fromDomain(KycCase kycCase) {
        KycCaseEntity entity = new KycCaseEntity();
        entity.id = kycCase.id();
        entity.customerId = kycCase.customerId();
        entity.status = kycCase.status();
        entity.assignedTo = kycCase.assignedTo();
        entity.slaDeadline = kycCase.slaDeadline();
        entity.rejectionReason = kycCase.rejectionReason();
        entity.tenantId = kycCase.tenantId();
        entity.createdAt = kycCase.createdAt();
        entity.updatedAt = kycCase.updatedAt();
        entity.version = kycCase.version();

        if (kycCase.riskScore() != null) {
            entity.riskScoreValue = kycCase.riskScore().value();
            entity.riskBand = kycCase.riskScore().band();
            entity.hasSanctionsHit = kycCase.riskScore().hasSanctionsHit();
            entity.hasPepHit = kycCase.riskScore().hasPepHit();
            try {
                entity.factorsJson = MAPPER.writeValueAsString(kycCase.riskScore().factors());
            } catch (Exception e) {
                entity.factorsJson = "[]";
            }
        }
        return entity;
    }

    public KycCase toDomain() {
        List<RiskFactor> factors = Collections.emptyList();
        if (factorsJson != null && !factorsJson.isBlank()) {
            try {
                factors = MAPPER.readValue(factorsJson, new TypeReference<List<RiskFactor>>() {});
            } catch (Exception e) {
                // fallback
            }
        }

        RiskScore score = new RiskScore(
            riskScoreValue != null ? riskScoreValue : BigDecimal.ZERO,
            riskBand != null ? riskBand : RiskBand.LOW,
            hasSanctionsHit,
            hasPepHit,
            factors,
            updatedAt
        );

        return new KycCase(
            id,
            customerId,
            status,
            score,
            assignedTo,
            slaDeadline,
            rejectionReason,
            tenantId,
            createdAt,
            updatedAt,
            version
        );
    }

    // Getters and Setters
    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public KycStatus getStatus() { return status; }
    public void setStatus(KycStatus status) { this.status = status; }
    public BigDecimal getRiskScoreValue() { return riskScoreValue; }
    public RiskBand getRiskBand() { return riskBand; }
    public boolean isHasSanctionsHit() { return hasSanctionsHit; }
    public boolean isHasPepHit() { return hasPepHit; }
    public String getFactorsJson() { return factorsJson; }
    public UUID getAssignedTo() { return assignedTo; }
    public Instant getSlaDeadline() { return slaDeadline; }
    public void setSlaDeadline(Instant slaDeadline) { this.slaDeadline = slaDeadline; }
    public String getRejectionReason() { return rejectionReason; }
    public UUID getTenantId() { return tenantId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public int getVersion() { return version; }
}
