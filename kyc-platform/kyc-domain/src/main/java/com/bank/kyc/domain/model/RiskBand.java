package com.bank.kyc.domain.model;

import java.math.BigDecimal;

public enum RiskBand {
    LOW, MEDIUM, HIGH, VERY_HIGH;

    public static RiskBand from(BigDecimal score) {
        if (score.compareTo(new BigDecimal("25")) < 0) return LOW;
        if (score.compareTo(new BigDecimal("50")) < 0) return MEDIUM;
        if (score.compareTo(new BigDecimal("75")) < 0) return HIGH;
        return VERY_HIGH;
    }
}
