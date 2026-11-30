package com.company.wallet.infrastructure.persistence.repository;

import com.company.wallet.infrastructure.persistence.entity.TransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SpringDataTransactionRepository extends JpaRepository<TransactionEntity, String> {

    List<TransactionEntity> findBySourceWalletIdOrDestinationWalletIdOrderByCreatedAtDesc(
            String sourceWalletId,
            String destinationWalletId
    );
}
