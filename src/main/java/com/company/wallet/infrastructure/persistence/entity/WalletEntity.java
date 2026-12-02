package com.company.wallet.infrastructure.persistence.entity;

import com.company.wallet.domain.Wallet;
import com.company.wallet.domain.Money;
import com.company.wallet.domain.WalletStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "wallets")
public class WalletEntity {

    @Id
    @Column(name = "wallet_id", length = 36, nullable = false)
    private String walletId;

    @Column(name = "customer_id", length = 50, nullable = false)
    private String customerId;

    @Column(name = "balance", precision = 19, scale = 2, nullable = false)
    private BigDecimal balance;

    @Column(name = "currency", length = 10, nullable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", length = 20, nullable = false)
    private WalletStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected WalletEntity() {
    }

    public WalletEntity(
            String walletId,
            String customerId,
            BigDecimal balance,
            String currency,
            WalletStatus status,
            LocalDateTime createdAt
    ) {
        this.walletId = walletId;
        this.customerId = customerId;
        this.balance = balance;
        this.currency = currency;
        this.status = status;
        this.createdAt = createdAt;
    }

    public String getWalletId() {
        return walletId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public String getCurrency() {
        return currency;
    }

    public WalletStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public static WalletEntity fromDomain(Wallet wallet) {
        return new WalletEntity(
                wallet.getWalletId(),
                wallet.getCustomerId(),
                wallet.getBalance().getAmount(),
                wallet.getBalance().getCurrency(),
                wallet.getStatus(),
                wallet.getCreatedAt()
        );
    }

    public Wallet toDomain() {
        return Wallet.restore(
                walletId,
                customerId,
                new Money(balance, currency),
                status,
                createdAt
        );
    }
}
