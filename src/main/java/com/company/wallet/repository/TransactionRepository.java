package com.company.wallet.repository;

import com.company.wallet.domain.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TransactionRepository {
    void save(Transaction transaction);
    List<Transaction> findAll();
    Page<Transaction> findByWalletId(String walletId, Pageable pageable);
}
