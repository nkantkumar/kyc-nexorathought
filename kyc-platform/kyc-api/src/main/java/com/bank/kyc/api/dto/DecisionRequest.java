package com.bank.kyc.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionRequest(
    @NotNull String decision, // APPROVED, REJECTED, ESCALATED
    @NotBlank @Size(min = 10, max = 2000) String reason
) {}
