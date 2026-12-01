package com.company.wallet.service;

import com.company.wallet.domain.Money;
import com.company.wallet.domain.Transaction;
import com.company.wallet.domain.TransactionStatus;
import com.company.wallet.domain.TransactionType;
import com.company.wallet.repository.TransactionRepository;
import com.company.wallet.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Service
public class TransactionAuditService {

    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;

    public TransactionAuditService(
            TransactionRepository transactionRepository,
            WalletRepository walletRepository
    ) {
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
        this.walletRepository = Objects.requireNonNull(walletRepository);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailedTransaction(
            TransactionType type,
            String sourceWalletId,
            String destinationWalletId,
            Money amount,
            String failureReason
    ) {
        Objects.requireNonNull(type, "Transaction type must not be null");
        Objects.requireNonNull(amount, "Transaction amount must not be null");

        Transaction failedTransaction = Transaction.restore(
                UUID.randomUUID().toString(),
                existingWalletId(sourceWalletId),
                existingWalletId(destinationWalletId),
                amount,
                type,
                TransactionStatus.FAILED,
                failureReason,
                LocalDateTime.now()
        );
        transactionRepository.save(failedTransaction);
    }

    private String existingWalletId(String walletId) {
        if (walletId == null || walletId.isBlank() || !walletRepository.existsById(walletId)) {
            return null;
        }
        return walletId;
    }
}
