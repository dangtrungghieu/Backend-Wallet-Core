package com.company.wallet.api.dto;

import com.company.wallet.domain.Wallet;
import com.company.wallet.domain.WalletStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record WalletResponse(
        String walletId,
        String customerId,
        BigDecimal balance,
        String currency,
        WalletStatus status,
        LocalDateTime createdAt
) {
    public static WalletResponse from(Wallet wallet) {
        return new WalletResponse(
                wallet.getWalletId(),
                wallet.getCustomerId(),
                wallet.getBalance().getAmount(),
                wallet.getBalance().getCurrency(),
                wallet.getStatus(),
                wallet.getCreatedAt()
        );
    }
}
