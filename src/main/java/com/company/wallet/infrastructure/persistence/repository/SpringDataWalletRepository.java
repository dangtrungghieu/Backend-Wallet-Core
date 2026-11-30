package com.company.wallet.infrastructure.persistence.repository;

import com.company.wallet.infrastructure.persistence.entity.WalletEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataWalletRepository extends JpaRepository<WalletEntity, String> {
}
