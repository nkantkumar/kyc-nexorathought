package com.bank.kyc.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record RiskScore(
    BigDecimal value,
    RiskBand band,
    boolean hasSanctionsHit,
    boolean hasPepHit,
    List<RiskFactor> factors,
    Instant computedAt
) {
    public RiskScore {
        Objects.requireNonNull(value, "Risk score value required");
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Score must be 0-100");
        }
        factors = List.copyOf(factors);
    }
}
