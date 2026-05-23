package com.bank.kyc.domain.model;

import java.math.BigDecimal;

public record RiskFactor(
    String name,
    BigDecimal weight,
    String description,
    String severity
) {}
