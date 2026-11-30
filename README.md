# Wallet Core

A REST API for managing digital wallets and transfers, built with Java 17 and Spring Boot. The project demonstrates a layered backend design, domain-focused business rules, persistence through Spring Data JPA, and automated unit and integration tests.

## 1. Project Overview & Key Business Rules

The API supports wallet creation, balance lookup, deposits, withdrawals, transfers, and transaction history.

- Monetary values use `BigDecimal` and are stored with two decimal places; floating-point types are avoided for money.
- Deposits and withdrawals must be positive, and a wallet cannot be withdrawn below zero.
- Transactions expose `SUCCESS` and `FAILED` statuses; failed operations carry a reason when recorded.
- A wallet cannot transfer money to itself. Transactions also require an active wallet and matching currencies.
- Transfer processing updates both wallets and records the successful transaction as one transactional operation.

## 2. Tech Stack & Layered Architecture

- Java 17, Maven
- Spring Boot 3.2.5, Spring MVC, Bean Validation
- Spring Data JPA / Hibernate, MySQL 8
- JUnit 5, Spring Boot Test, MockMvc
- Docker and Docker Compose

```text
HTTP Client
    |
    v
REST API (Controller + validated DTOs)
    |
    v
WalletService
    |
    v
Domain (Wallet, Money, Transaction, business rules)
    |
    v
Repository interfaces
    |
    v
JPA adapters -> Spring Data JPA -> JPA entities
                                  |
                                  v
                               MySQL
```

The controller translates HTTP input into domain values and delegates operations to `WalletService`. Repository adapters map between domain objects and JPA entities.

## 3. Database Schema

The schema is configured for the `wallet_core` database. Hibernate is configured with `ddl-auto=update`; see `src/main/resources/db/schema.sql` for the SQL schema reference.

| Table | Main columns | Constraints and purpose |
|---|---|---|
| `wallets` | `wallet_id`, `customer_id`, `balance`, `currency`, `status`, `created_at` | `wallet_id` is the primary key. `customer_id`, `balance`, `currency`, `status`, and `created_at` are required. `balance` uses `DECIMAL(19,2)` and the SQL reference includes a non-negative check. |
| `transactions` | `transaction_id`, `source_wallet_id`, `destination_wallet_id`, `amount`, `currency`, `type`, `status`, `failure_reason`, `created_at` | `transaction_id` is the primary key. `amount`, `currency`, `type`, `status`, and `created_at` are required. The SQL reference includes a positive-amount check and foreign keys from wallet IDs to `wallets.wallet_id`. Source/destination IDs can be null for deposit/withdrawal transactions. |

Enums are persisted as their string names. The JPA entities store wallet IDs as scalar values; the transaction entity does not use a `@ManyToOne` relationship.

## 4. API Endpoints Reference

Base URL: `http://localhost:8080`

| Method | Endpoint | Request JSON | Success response / status |
|---|---|---|---|
| `POST` | `/api/wallets` | `{"customerId":"CUSTOMER-001","currency":"VND"}` | Wallet object; `201 Created` |
| `GET` | `/api/wallets/{walletId}` | — | Wallet object with current balance; `200 OK` |
| `POST` | `/api/wallets/{walletId}/deposit` | `{"amount":500000,"currency":"VND"}` | Transaction object; `200 OK` |
| `POST` | `/api/wallets/{walletId}/withdraw` | `{"amount":50000,"currency":"VND"}` | Transaction object; `200 OK` |
| `POST` | `/api/wallets/{walletId}/transfer` | `{"destinationWalletId":"<destination-wallet-id>","amount":20000,"currency":"VND"}` | Transaction object; `200 OK` |
| `GET` | `/api/wallets/{walletId}/transactions` | — | Array of transaction objects; `200 OK` |

Example wallet response:

```json
{
  "walletId": "c07e4731-5d4b-4e20-b25b-973ea0a7c944",
  "customerId": "CUSTOMER-001",
  "balance": 500000.00,
  "currency": "VND",
  "status": "ACTIVE",
  "createdAt": "2026-11-30T10:15:30"
}
```

Example transaction response:

```json
{
  "transactionId": "e1987593-3fb2-4822-b69e-b31a96d50910",
  "sourceWalletId": null,
  "destinationWalletId": "c07e4731-5d4b-4e20-b25b-973ea0a7c944",
  "amount": 500000.00,
  "currency": "VND",
  "type": "DEPOSIT",
  "status": "SUCCESS",
  "failureReason": null,
  "createdAt": "2026-11-30T10:16:00"
}
```

Validation errors and business exceptions use an error body with `code`, `message`, and `timestamp`. Expected error statuses include `400 Bad Request` for invalid input or insufficient balance, `404 Not Found` for an unknown wallet, and `409 Conflict` for an inactive wallet.

## 5. How to Run & Test

### Local Maven + MySQL

Requirements: JDK 17 and Maven 3.x. Start MySQL 8 (for example through XAMPP) and create the database:

```sql
CREATE DATABASE wallet_core;
```

The default local connection in `src/main/resources/application.properties` uses `localhost:3306`, user `root`, and an empty password. Adjust those properties if your local MySQL credentials differ.

```bash
mvn spring-boot:run
```

Run all unit and integration tests:

```bash
mvn test
```

The integration tests use the configured MySQL database, so MySQL must be available while running the test suite.

### Docker Compose

Docker Compose starts a MySQL 8 container and the API. MySQL is exposed on host port `3307` (container port `3306`), while the API is exposed on port `8080`. Compose waits for the database healthcheck before starting the API.

```bash
docker compose config
docker compose up --build
```

The Compose environment configures the app with:

- `SPRING_DATASOURCE_URL=jdbc:mysql://wallet-mysql:3306/wallet_core?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true`
- `SPRING_DATASOURCE_USERNAME=root`
- `SPRING_DATASOURCE_PASSWORD=root`

MySQL data is persisted in the `wallet-mysql-data` volume. Stop the services with `Ctrl+C`; remove the containers while keeping the volume with:

```bash
docker compose down
```

## 6. Key Engineering Decisions

- **Domain separated from JPA entities:** `Wallet` and `Transaction` represent business concepts, while persistence entities map database columns. Adapters perform the conversion, keeping persistence annotations out of the domain model.
- **Constructor injection:** Dependencies such as `WalletService` and repository adapters are explicit, final constructor-provided dependencies, improving testability and making wiring clear.
- **`@Transactional` on transfers:** The transfer operation updates two wallet records and saves a transaction; a transaction boundary is used so those database changes succeed or roll back together. Integration tests also use `@Transactional` so their database changes roll back after each test. Because failed transfer exceptions are rethrown, a failed-attempt record written inside that transfer transaction may also be rolled back.
