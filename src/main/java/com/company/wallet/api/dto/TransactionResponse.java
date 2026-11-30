package com.company.wallet.api.dto;

import com.company.wallet.domain.Transaction;
import com.company.wallet.domain.TransactionStatus;
import com.company.wallet.domain.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        String transactionId,
        String sourceWalletId,
        String destinationWalletId,
        BigDecimal amount,
        String currency,
        TransactionType type,
        TransactionStatus status,
        String failureReason,
        LocalDateTime createdAt
) {
    public static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getTransactionId(),
                transaction.getSourceWalletId(),
                transaction.getDestinationWalletId(),
                transaction.getAmount().getAmount(),
                transaction.getAmount().getCurrency(),
                transaction.getType(),
                transaction.getStatus(),
                transaction.getFailureReason(),
                transaction.getCreatedAt()
        );
    }
}
