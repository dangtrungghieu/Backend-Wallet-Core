package com.company.wallet.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record TransferRequest(
        @NotBlank String destinationWalletId,
        @NotNull @Positive BigDecimal amount,
        @NotBlank String currency
) {
}
