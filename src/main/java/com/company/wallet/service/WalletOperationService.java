package com.company.wallet.service;

import com.company.wallet.domain.Money;
import com.company.wallet.domain.Transaction;
import com.company.wallet.domain.TransactionStatus;
import com.company.wallet.domain.Wallet;
import com.company.wallet.exception.SelfTransferException;
import com.company.wallet.exception.WalletNotFoundException;
import com.company.wallet.repository.TransactionRepository;
import com.company.wallet.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
public class WalletOperationService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;

    public WalletOperationService(
            WalletRepository walletRepository,
            TransactionRepository transactionRepository
    ) {
        this.walletRepository = Objects.requireNonNull(walletRepository);
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
    }

    @Transactional
    public Transaction deposit(String walletId, Money amount) {
        Wallet wallet = findWalletForUpdate(walletId);
        wallet.deposit(amount);
        walletRepository.save(wallet);

        Transaction transaction = Transaction.forDeposit(
                walletId,
                amount,
                TransactionStatus.SUCCESS,
                null
        );
        transactionRepository.save(transaction);
        return transaction;
    }

    @Transactional
    public Transaction withdraw(String walletId, Money amount) {
        Wallet wallet = findWalletForUpdate(walletId);
        wallet.withdraw(amount);
        walletRepository.save(wallet);

        Transaction transaction = Transaction.forWithdraw(
                walletId,
                amount,
                TransactionStatus.SUCCESS,
                null
        );
        transactionRepository.save(transaction);
        return transaction;
    }

    @Transactional
    public Transaction transfer(String sourceWalletId, String destinationWalletId, Money amount) {
        if (sourceWalletId == null || destinationWalletId == null) {
            throw new WalletNotFoundException("Không tìm thấy ví nguồn hoặc ví đích.");
        }
        if (sourceWalletId.equals(destinationWalletId)) {
            throw new SelfTransferException("Không thể chuyển tiền cho chính mình!");
        }

        Wallet sourceWallet;
        Wallet destinationWallet;
        if (sourceWalletId.compareTo(destinationWalletId) < 0) {
            sourceWallet = findWalletForUpdate(sourceWalletId);
            destinationWallet = findWalletForUpdate(destinationWalletId);
        } else {
            destinationWallet = findWalletForUpdate(destinationWalletId);
            sourceWallet = findWalletForUpdate(sourceWalletId);
        }

        boolean sourceDebited = false;
        try {
            sourceWallet.withdraw(amount);
            sourceDebited = true;
            destinationWallet.deposit(amount);
        } catch (RuntimeException exception) {
            if (sourceDebited) {
                sourceWallet.deposit(amount);
            }
            throw exception;
        }
        walletRepository.save(sourceWallet);
        walletRepository.save(destinationWallet);

        Transaction transaction = Transaction.forTransfer(
                sourceWalletId,
                destinationWalletId,
                amount,
                TransactionStatus.SUCCESS,
                null
        );
        transactionRepository.save(transaction);
        return transaction;
    }

    private Wallet findWalletForUpdate(String walletId) {
        return walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new WalletNotFoundException("Không tìm thấy ví: " + walletId));
    }
}
