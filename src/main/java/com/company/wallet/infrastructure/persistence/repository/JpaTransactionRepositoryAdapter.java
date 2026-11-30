package com.company.wallet.infrastructure.persistence.repository;

import com.company.wallet.domain.Transaction;
import com.company.wallet.infrastructure.persistence.entity.TransactionEntity;
import com.company.wallet.repository.TransactionRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@Primary
public class JpaTransactionRepositoryAdapter implements TransactionRepository {

    private final SpringDataTransactionRepository springDataTransactionRepository;

    public JpaTransactionRepositoryAdapter(SpringDataTransactionRepository springDataTransactionRepository) {
        this.springDataTransactionRepository = springDataTransactionRepository;
    }

    @Override
    public void save(Transaction transaction) {
        springDataTransactionRepository.save(
                TransactionEntity.fromDomain(transaction)
        );
    }

    @Override
    public List<Transaction> findAll() {
        return springDataTransactionRepository.findAll().stream()
                .map(TransactionEntity::toDomain)
                .toList();
    }

    @Override
    public List<Transaction> findByWalletId(String walletId) {
        return springDataTransactionRepository
                .findBySourceWalletIdOrDestinationWalletIdOrderByCreatedAtDesc(walletId, walletId)
                .stream()
                .map(TransactionEntity::toDomain)
                .toList();
    }
}
