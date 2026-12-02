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
- `api/dto/`, `api/controller/`, and `api/exception/`: validated REST request/response DTOs, six wallet endpoints, and centralized HTTP error mapping. `WalletService` is a Spring bean and exposes wallet lookup for the read endpoint.
- `src/main/resources/`: MySQL configuration and SQL schema. Transaction persistence includes currency so `Money` can be reconstructed.

## Integration tests
- `src/test/java/com/company/wallet/api/controller/WalletControllerIntegrationTest.java` covers wallet creation, validation failure, deposit/transfer balance changes, and transfer failures using MockMvc. Each test cleans up uniquely identified fixture data.

## Docker
- Root-level `Dockerfile` builds the Spring Boot jar with Maven/Java 17 in a multi-stage image and runs it on the Java 17 JRE image.
- `.dockerignore` excludes build output and IDE/Git files from the build context.
- `docker-compose.yml` runs MySQL 8 and the API; the API waits for MySQL's healthcheck, and MySQL data is kept in the `wallet-mysql-data` volume.

## Documentation
- Replaced the outdated root `README.md` with an English project guide covering business rules, architecture, schema, API examples, local/Docker run instructions, and engineering decisions.

## Transaction failure audit
- Added `TransactionAuditService.recordFailedTransaction(...)`, which persists failed deposit/withdrawal/transfer records with `Propagation.REQUIRES_NEW`.
- `WalletService` invokes this separately injected service for business-rule failures after the transactional wallet operation has rolled back. Unpersistable references to missing wallets are stored as null while the exception message remains in `failureReason`.
- The transfer integration test verifies unchanged balances and a committed `FAILED` transaction with its reason. Its fixtures are cleaned explicitly because a `REQUIRES_NEW` record intentionally survives the failed transfer rollback.

## Concurrency control
- Added pessimistic write locking to `SpringDataWalletRepository.findByIdForUpdate(...)` and exposed it through the wallet repository adapter/interface.
- Added `WalletOperationService` as the transactional boundary for deposits, withdrawals, and transfers. Each operation locks rows before balance changes and locks cross-transfer wallets by ascending `walletId`; `WalletService` audits business errors after the transactional operation has rolled back.
- Added `src/test/java/com/company/wallet/service/WalletConcurrencyIntegrationTest.java` for concurrent withdrawals, cross-transfers, and deposit/withdraw pairs. It verifies no lost updates, expected failed withdrawals, total balance preservation, and no deadlock.

## Schema and API
- Made `src/main/resources/db/schema.sql` the schema source of truth. Idempotent SQL initialization creates tables before Hibernate `validate`; the schema defines balance/amount checks, foreign keys, and `failure_reason`.
- Explicitly mapped JPA enums to JDBC `VARCHAR` to keep Hibernate schema validation aligned with the SQL schema on MySQL.
- Transaction history is pageable end-to-end through the Spring Data repository, persistence adapter, service, and controller. The endpoint defaults to page size 20 sorted by `createdAt` descending.
- Added domain hydration tests rejecting invalid persisted wallet and transaction state.
- Updated README architecture, schema/ERD, pagination documentation, and test count.

## Next step
Run `mvn test` after future changes to persistence or transaction boundaries. The current suite passes with 31 tests (0 failures, 0 errors).
