package com.company.wallet.api.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateWalletRequest(
        @NotBlank String customerId,
        @NotBlank String currency
) {
}
