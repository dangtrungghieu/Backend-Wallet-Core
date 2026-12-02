package com.company.wallet.service;

import com.company.wallet.domain.Money;
import com.company.wallet.exception.InsufficientBalanceException;
import com.company.wallet.domain.TransactionType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class WalletConcurrencyIntegrationTest {

    private static final String VND = "VND";
    private static final BigDecimal WITHDRAW_AMOUNT = new BigDecimal("200000");
    private static final int THREAD_COUNT = 10;

    @Autowired
    private WalletService walletService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String testCustomerPrefix;
    private ExecutorService executorService;

    @BeforeEach
    void setUp() {
        testCustomerPrefix = "CI-" + UUID.randomUUID().toString().substring(0, 8) + "-";
    }

    @AfterEach
    void cleanUpTestData() throws InterruptedException {
        if (executorService != null) {
            executorService.shutdownNow();
            assertTrue(executorService.awaitTermination(10, TimeUnit.SECONDS));
        }

        String customerPattern = testCustomerPrefix + "%";
        jdbcTemplate.update("""
                DELETE FROM transactions
                WHERE source_wallet_id IN (
                    SELECT wallet_id FROM wallets WHERE customer_id LIKE ?
                )
                OR destination_wallet_id IN (
                    SELECT wallet_id FROM wallets WHERE customer_id LIKE ?
                )
                """, customerPattern, customerPattern);
        jdbcTemplate.update("DELETE FROM wallets WHERE customer_id LIKE ?", customerPattern);
    }

    @Test
    @DisplayName("Concurrent withdrawals cannot spend more than wallet balance")
    void concurrentWithdrawals_onlyAllowAffordableWithdrawalsAndAuditFailures() throws Exception {
        String walletId = createWallet("WITHDRAW");
        walletService.deposit(walletId, new Money(new BigDecimal("1000000"), VND));

        List<Boolean> results = executeTogether(index -> () -> {
            try {
                walletService.withdraw(walletId, new Money(WITHDRAW_AMOUNT, VND));
                return true;
            } catch (InsufficientBalanceException exception) {
                return false;
            }
        });

        long successfulWithdrawals = results.stream().filter(Boolean::booleanValue).count();
        long failedWithdrawals = results.size() - successfulWithdrawals;
        assertEquals(5, successfulWithdrawals);
        assertEquals(5, failedWithdrawals);
        assertMoneyEquals("0", walletService.getBalance(walletId).getAmount());

        assertEquals(5, countWithdrawals(walletId, "SUCCESS"));
        assertEquals(5, countWithdrawals(walletId, "FAILED"));
        assertEquals(10, countWithdrawals(walletId, null));
    }

    @Test
    @DisplayName("Concurrent deposits and withdrawals preserve balance without lost updates")
    void concurrentDepositsAndWithdrawals_preserveExpectedBalance() throws Exception {
        String walletId = createWallet("DEPOSIT-WITHDRAW");
        walletService.deposit(walletId, new Money(new BigDecimal("500000"), VND));
        BigDecimal operationAmount = new BigDecimal("100000");

        List<Boolean> results = executeTogether(index -> () -> {
            Money amount = new Money(operationAmount, VND);
            if (index < THREAD_COUNT / 2) {
                walletService.deposit(walletId, amount);
            } else {
                walletService.withdraw(walletId, amount);
            }
            return true;
        });

        assertEquals(THREAD_COUNT, results.size());
        assertMoneyEquals("500000", walletService.getBalance(walletId).getAmount());
        assertEquals(6, countTransactions(walletId, TransactionType.DEPOSIT, "SUCCESS"));
        assertEquals(5, countTransactions(walletId, TransactionType.WITHDRAW, "SUCCESS"));
    }

    @Test
    @DisplayName("Cross transfers lock wallets consistently and preserve total balance")
    void concurrentCrossTransfers_completeWithoutDeadlockAndPreserveTotalBalance() throws Exception {
        String walletA = createWallet("CROSS-A");
        String walletB = createWallet("CROSS-B");
        walletService.deposit(walletA, new Money(new BigDecimal("1000000"), VND));
        walletService.deposit(walletB, new Money(new BigDecimal("1000000"), VND));

        List<Boolean> results = executeTogether(index -> () -> {
            if (index % 2 == 0) {
                walletService.transfer(walletA, walletB, new Money(new BigDecimal("100000"), VND));
            } else {
                walletService.transfer(walletB, walletA, new Money(new BigDecimal("100000"), VND));
            }
            return true;
        });

        assertEquals(THREAD_COUNT, results.size());
        BigDecimal balanceA = walletService.getBalance(walletA).getAmount();
        BigDecimal balanceB = walletService.getBalance(walletB).getAmount();
        assertMoneyEquals("2000000", balanceA.add(balanceB));
    }

    private String createWallet(String suffix) {
        return walletService.createWallet(testCustomerPrefix + suffix, VND).getWalletId();
    }

    private List<Boolean> executeTogether(IntFunction<Callable<Boolean>> taskFactory) throws Exception {
        executorService = Executors.newFixedThreadPool(THREAD_COUNT);
        CountDownLatch ready = new CountDownLatch(THREAD_COUNT);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < THREAD_COUNT; i++) {
            Callable<Boolean> task = taskFactory.apply(i);
            futures.add(executorService.submit(() -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Timed out waiting for concurrent start signal.");
                }
                return task.call();
            }));
        }

        assertTrue(ready.await(10, TimeUnit.SECONDS), "Workers did not become ready.");
        start.countDown();

        List<Boolean> results = new ArrayList<>();
        for (Future<Boolean> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        executorService.shutdown();
        assertTrue(executorService.awaitTermination(10, TimeUnit.SECONDS));
        return results;
    }

    private int countWithdrawals(String walletId, String status) {
        if (status == null) {
            return jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM transactions WHERE source_wallet_id = ? AND type = 'WITHDRAW'",
                    Integer.class,
                    walletId
            );
        }

        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM transactions WHERE source_wallet_id = ? AND type = 'WITHDRAW' AND status = ?",
                Integer.class,
                walletId,
                status
        );
    }

    private int countTransactions(String walletId, TransactionType type, String status) {
        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM transactions
                WHERE (source_wallet_id = ? OR destination_wallet_id = ?)
                  AND type = ? AND status = ?
                """,
                Integer.class,
                walletId,
                walletId,
                type.name(),
                status
        );
    }

    private void assertMoneyEquals(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }
}
