package com.company.wallet.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WalletDomainTest {

    @Test
    @DisplayName("Restore wallet with valid persisted state")
    void restore_withValidData_recreatesWallet() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 2, 10, 0);
        Wallet wallet = Wallet.restore(
                "wallet-1",
                "customer-1",
                new Money(new BigDecimal("125.50"), "VND"),
                WalletStatus.ACTIVE,
                createdAt
        );

        assertEquals("wallet-1", wallet.getWalletId());
        assertEquals("customer-1", wallet.getCustomerId());
        assertEquals(new BigDecimal("125.50"), wallet.getBalance().getAmount());
        assertEquals(createdAt, wallet.getCreatedAt());
    }

    @Test
    @DisplayName("Reject wallet hydration with missing required fields")
    void restore_withMissingRequiredFields_rejectsInvalidState() {
        Money balance = new Money(BigDecimal.ZERO, "VND");
        LocalDateTime createdAt = LocalDateTime.now();

        assertThrows(IllegalArgumentException.class,
                () -> Wallet.restore(" ", "customer-1", balance, WalletStatus.ACTIVE, createdAt));
        assertThrows(IllegalArgumentException.class,
                () -> Wallet.restore("wallet-1", null, balance, WalletStatus.ACTIVE, createdAt));
        assertThrows(NullPointerException.class,
                () -> Wallet.restore("wallet-1", "customer-1", null, WalletStatus.ACTIVE, createdAt));
        assertThrows(NullPointerException.class,
                () -> Wallet.restore("wallet-1", "customer-1", balance, null, createdAt));
        assertThrows(NullPointerException.class,
                () -> Wallet.restore("wallet-1", "customer-1", balance, WalletStatus.ACTIVE, null));
    }

    @Test
    @DisplayName("Reject a negative persisted wallet balance")
    void restore_withNegativeBalance_rejectsInvalidState() {
        assertThrows(IllegalArgumentException.class,
                () -> new Money(new BigDecimal("-0.01"), "VND"));
    }
}
