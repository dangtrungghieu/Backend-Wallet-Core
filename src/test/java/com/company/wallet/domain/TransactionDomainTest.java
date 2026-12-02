package com.company.wallet.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransactionDomainTest {

    @Test
    @DisplayName("Restore a valid failed audit transaction without an existing wallet reference")
    void restore_withValidFailedAudit_recreatesTransaction() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 2, 10, 0);
        Transaction transaction = Transaction.restore(
                "transaction-1",
                null,
                null,
                new Money(new BigDecimal("100.00"), "VND"),
                TransactionType.DEPOSIT,
                TransactionStatus.FAILED,
                "Wallet was not found",
                createdAt
        );

        assertEquals("transaction-1", transaction.getTransactionId());
        assertEquals(TransactionStatus.FAILED, transaction.getStatus());
        assertEquals("Wallet was not found", transaction.getFailureReason());
        assertEquals(createdAt, transaction.getCreatedAt());
    }

    @Test
    @DisplayName("Reject transaction hydration with missing or inconsistent required fields")
    void restore_withInvalidPersistedFields_rejectsInvalidState() {
        Money amount = new Money(new BigDecimal("10.00"), "VND");
        LocalDateTime createdAt = LocalDateTime.now();

        assertThrows(IllegalArgumentException.class,
                () -> Transaction.restore(" ", null, "wallet-1", amount,
                        TransactionType.DEPOSIT, TransactionStatus.SUCCESS, null, createdAt));
        assertThrows(NullPointerException.class,
                () -> Transaction.restore("transaction-1", null, "wallet-1", null,
                        TransactionType.DEPOSIT, TransactionStatus.SUCCESS, null, createdAt));
        assertThrows(NullPointerException.class,
                () -> Transaction.restore("transaction-1", null, "wallet-1", amount,
                        null, TransactionStatus.SUCCESS, null, createdAt));
        assertThrows(NullPointerException.class,
                () -> Transaction.restore("transaction-1", null, "wallet-1", amount,
                        TransactionType.DEPOSIT, null, null, createdAt));
        assertThrows(NullPointerException.class,
                () -> Transaction.restore("transaction-1", null, "wallet-1", amount,
                        TransactionType.DEPOSIT, TransactionStatus.SUCCESS, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> Transaction.restore("transaction-1", null, null, amount,
                        TransactionType.DEPOSIT, TransactionStatus.SUCCESS, null, createdAt));
        assertThrows(IllegalArgumentException.class,
                () -> Transaction.restore("transaction-1", "wallet-1", null,
                        new Money(BigDecimal.ZERO, "VND"),
                        TransactionType.WITHDRAW, TransactionStatus.SUCCESS, null, createdAt));
        assertThrows(IllegalArgumentException.class,
                () -> Transaction.restore("transaction-1", "wallet-1", null, amount,
                        TransactionType.WITHDRAW, TransactionStatus.FAILED, " ", createdAt));
    }
}
