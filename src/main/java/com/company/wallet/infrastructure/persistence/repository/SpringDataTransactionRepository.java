package com.company.wallet.infrastructure.persistence.repository;

import com.company.wallet.infrastructure.persistence.entity.TransactionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataTransactionRepository extends JpaRepository<TransactionEntity, String> {

    Page<TransactionEntity> findBySourceWalletIdOrDestinationWalletId(
            String sourceWalletId,
            String destinationWalletId,
            Pageable pageable
    );
}
