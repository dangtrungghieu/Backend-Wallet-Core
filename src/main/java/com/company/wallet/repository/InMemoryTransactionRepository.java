package com.company.wallet.repository;

import com.company.wallet.domain.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public class InMemoryTransactionRepository implements TransactionRepository{
    private final List<Transaction> transactions = new CopyOnWriteArrayList<>();
    @Override
    public void save(Transaction transaction){
        Objects.requireNonNull(transaction, "Transaction không được null");
        transactions.add(transaction);
    }
    @Override
    public List<Transaction> findAll() {
        return List.copyOf(transactions);
    }
    @Override
    public Page<Transaction> findByWalletId(String walletId, Pageable pageable) {
        List<Transaction> matchingTransactions = new ArrayList<>(transactions.stream()
                .filter(transaction -> walletId.equals(transaction.getDestinationWalletId())
                        || walletId.equals(transaction.getSourceWalletId()))
                .toList());
        Comparator<Transaction> comparator = null;
        for (Sort.Order order : pageable.getSort()) {
            Comparator<Transaction> fieldComparator = comparatorFor(order.getProperty());
            if (order.isDescending()) {
                fieldComparator = fieldComparator.reversed();
            }
            comparator = comparator == null ? fieldComparator : comparator.thenComparing(fieldComparator);
        }
        if (comparator != null) {
            matchingTransactions.sort(comparator);
        }
        if (pageable.isUnpaged()) {
            return new PageImpl<>(matchingTransactions);
        }
        int start = (int) Math.min(pageable.getOffset(), matchingTransactions.size());
        int end = Math.min(start + pageable.getPageSize(), matchingTransactions.size());
        return new PageImpl<>(matchingTransactions.subList(start, end), pageable, matchingTransactions.size());
    }

    private Comparator<Transaction> comparatorFor(String property) {
        return switch (property) {
            case "transactionId" -> Comparator.comparing(Transaction::getTransactionId);
            case "sourceWalletId" -> Comparator.comparing(
                    Transaction::getSourceWalletId,
                    Comparator.nullsFirst(Comparator.naturalOrder())
            );
            case "destinationWalletId" -> Comparator.comparing(
                    Transaction::getDestinationWalletId,
                    Comparator.nullsFirst(Comparator.naturalOrder())
            );
            case "amount" -> Comparator.comparing(transaction -> transaction.getAmount().getAmount());
            case "currency" -> Comparator.comparing(transaction -> transaction.getAmount().getCurrency());
            case "type" -> Comparator.comparing(transaction -> transaction.getType().name());
            case "status" -> Comparator.comparing(transaction -> transaction.getStatus().name());
            case "failureReason" -> Comparator.comparing(
                    Transaction::getFailureReason,
                    Comparator.nullsFirst(Comparator.naturalOrder())
            );
            case "createdAt" -> Comparator.comparing(Transaction::getCreatedAt);
            default -> throw new IllegalArgumentException("Unknown transaction sort property: " + property);
        };
    }
}
