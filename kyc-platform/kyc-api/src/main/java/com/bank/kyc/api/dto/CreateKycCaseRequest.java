package com.bank.kyc.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateKycCaseRequest(
    @NotNull UUID customerId,
    @NotNull UUID tenantId
) {}
