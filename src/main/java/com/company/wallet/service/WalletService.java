package com.company.wallet.service;

import com.company.wallet.domain.Money;
import com.company.wallet.domain.Transaction;
import com.company.wallet.domain.TransactionStatus;
import com.company.wallet.domain.TransactionType;
import com.company.wallet.domain.Wallet;
import com.company.wallet.exception.InvalidAmountException;
import com.company.wallet.exception.WalletException;
import com.company.wallet.exception.WalletInactiveException;
import com.company.wallet.exception.WalletNotFoundException;
import com.company.wallet.repository.TransactionRepository;
import com.company.wallet.repository.WalletRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class WalletService {
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionAuditService transactionAuditService;
    private final WalletOperationService walletOperationService;

    public WalletService(
            WalletRepository walletRepository,
            TransactionRepository transactionRepository,
            TransactionAuditService transactionAuditService,
            WalletOperationService walletOperationService
    ) {
        this.walletRepository = Objects.requireNonNull(walletRepository);
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
        this.transactionAuditService = Objects.requireNonNull(transactionAuditService);
        this.walletOperationService = Objects.requireNonNull(walletOperationService);
    }
    public synchronized Wallet createWallet(String customerId, String currency){
        if (customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("customerId không hợp lệ!");
        }
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Đơn vị tiền tệ không hợp lệ!");
        }
        String walletId = UUID.randomUUID().toString();
        Wallet wallet = new Wallet(walletId, customerId.trim(), currency.trim().toUpperCase());
        walletRepository.save(wallet);
        return wallet;
    }
    private Wallet getWalletOrThrow(String walletId) {
        return walletRepository.findById(walletId).orElseThrow(() -> new WalletNotFoundException("Không tìm thấy ví: " + walletId));
    }

    public Wallet getWallet(String walletId) {
        return getWalletOrThrow(walletId);
    }

    public Money getBalance(String walletId){
        Wallet wallet = getWalletOrThrow(walletId);
        return wallet.getBalance();
    }

    public synchronized Transaction deposit(String walletId, Money amount){
        try {
            Wallet wallet = getWalletOrThrow(walletId);
            validateActive(wallet);
            validateAmount(amount);
            wallet.deposit(amount);
            walletRepository.save(wallet);
        }catch (RuntimeException ex){
            saveFailedDeposit(walletId, amount, ex);
            throw ex;
        }
        Transaction transaction = Transaction.forDeposit(walletId,amount,TransactionStatus.SUCCESS,null);
        transactionRepository.save(transaction);
        return transaction;
    }

    private void validateActive(Wallet wallet) {
        if (!wallet.getStatus().canTransact()) {
            throw new WalletInactiveException("Ví không ở trạng thái hoạt động!");
        }
    }

    private void validateAmount(Money amount) {
        if (amount == null || amount.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Số tiền giao dịch phải lớn hơn 0!");
        }
    }

    public Transaction withdraw(String walletId, Money amount) {
        try {
            return walletOperationService.withdraw(walletId, amount);
        } catch (RuntimeException ex) {
            if (isBusinessRuleFailure(ex) && isValidWalletId(walletId) && amount != null) {
                transactionAuditService.recordFailedTransaction(
                        TransactionType.WITHDRAW,
                        walletId,
                        null,
                        amount,
                        getFailureReason(ex)
                );
            }
            throw ex;
        }
    }

    public Transaction transfer(String sourceWalletId, String destinationWalletId, Money amount) {
        try {
            return walletOperationService.transfer(sourceWalletId, destinationWalletId, amount);
        } catch (RuntimeException ex) {
            if (isBusinessRuleFailure(ex)
                    && isValidWalletId(sourceWalletId)
                    && isValidWalletId(destinationWalletId)
                    && amount != null) {
                transactionAuditService.recordFailedTransaction(
                        TransactionType.TRANSFER,
                        sourceWalletId,
                        destinationWalletId,
                        amount,
                        getFailureReason(ex)
                );
            }
            throw ex;
        }
    }

    private boolean isValidWalletId(String walletId) {
        return walletId != null && !walletId.isBlank();
    }

    private String getFailureReason(RuntimeException ex) {
        return ex.getMessage() != null && !ex.getMessage().isBlank() ? ex.getMessage() : ex.getClass().getSimpleName();
    }

    private boolean isBusinessRuleFailure(RuntimeException exception) {
        return exception instanceof WalletException || exception instanceof IllegalArgumentException;
    }

    private void saveFailedDeposit(String walletId, Money amount, RuntimeException ex) {
        if (!isValidWalletId(walletId) || amount == null) {
            return;
        }
        transactionRepository.save(Transaction.forDeposit(walletId, amount, TransactionStatus.FAILED, getFailureReason(ex)));
    }

    public List<Transaction> getTransactionHistory(String walletId) {
        getWalletOrThrow(walletId);
        return transactionRepository.findByWalletId(walletId);
    }
}
