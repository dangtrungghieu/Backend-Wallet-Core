# Wallet Core Progress

## Files added
- `WalletApplication.java`: Spring Boot application entry point.
- `WalletEntity.java` and `TransactionEntity.java`: JPA mappings for `wallets` and `transactions`.
- `SpringDataWalletRepository.java` and `SpringDataTransactionRepository.java`: Spring Data JPA repositories.
- `JpaWalletRepositoryAdapter.java` and `JpaTransactionRepositoryAdapter.java`: adapters from the existing repository interfaces to JPA.

## Current structure
- `domain/`: wallet, transaction, money, and enums; `Wallet` and `Transaction` now expose restoration factories for database hydration.
- `service/` and `repository/`: existing business service and repository interfaces/in-memory implementations.
- `infrastructure/persistence/entity/`: JPA entities.
- `infrastructure/persistence/repository/`: Spring Data repositories and domain adapters.
- `src/main/resources/`: MySQL configuration and SQL schema. Transaction persistence includes currency so `Money` can be reconstructed.

## Next step
Run `mvn test`, then start with `mvn spring-boot:run` while XAMPP MySQL is running and `wallet_core` exists. Verify Hibernate creates or updates `wallets` and `transactions` in HeidiSQL.