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
- `src/test/java/com/company/wallet/api/controller/WalletControllerIntegrationTest.java` covers successful wallet creation, validation failure, deposit/transfer balance changes, and transfer beyond available balance using MockMvc. Class-level `@Transactional` rolls back database writes after each test.

## Docker
- Root-level `Dockerfile` builds the Spring Boot jar with Maven/Java 17 in a multi-stage image and runs it on the Java 17 JRE image.
- `.dockerignore` excludes build output and IDE/Git files from the build context.
- `docker-compose.yml` runs MySQL 8 and the API; the API waits for MySQL's healthcheck, and MySQL data is kept in the `wallet-mysql-data` volume.

## Documentation
- Replaced the outdated root `README.md` with an English project guide covering business rules, architecture, schema, API examples, local/Docker run instructions, and engineering decisions.

