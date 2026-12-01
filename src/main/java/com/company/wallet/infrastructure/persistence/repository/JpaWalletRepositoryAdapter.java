package com.company.wallet.infrastructure.persistence.repository;

import com.company.wallet.domain.Wallet;
import com.company.wallet.infrastructure.persistence.entity.WalletEntity;
import com.company.wallet.repository.WalletRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@Primary
public class JpaWalletRepositoryAdapter implements WalletRepository {

    private final SpringDataWalletRepository springDataWalletRepository;

    public JpaWalletRepositoryAdapter(SpringDataWalletRepository springDataWalletRepository) {
        this.springDataWalletRepository = springDataWalletRepository;
    }

    @Override
    public void save(Wallet wallet) {
        springDataWalletRepository.save(WalletEntity.fromDomain(wallet));
    }

    @Override
    public Optional<Wallet> findById(String walletId) {
        return springDataWalletRepository.findById(walletId)
                .map(WalletEntity::toDomain);
    }

    @Override
    public Optional<Wallet> findByIdForUpdate(String walletId) {
        return springDataWalletRepository.findByIdForUpdate(walletId)
                .map(WalletEntity::toDomain);
    }

    @Override
    public boolean existsById(String walletId) {
        return springDataWalletRepository.existsById(walletId);
    }
}
