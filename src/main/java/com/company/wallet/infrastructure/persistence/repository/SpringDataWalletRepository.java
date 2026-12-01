package com.company.wallet.infrastructure.persistence.repository;

import com.company.wallet.infrastructure.persistence.entity.WalletEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SpringDataWalletRepository extends JpaRepository<WalletEntity, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select wallet from WalletEntity wallet where wallet.walletId = :walletId")
    Optional<WalletEntity> findByIdForUpdate(@Param("walletId") String walletId);
}
