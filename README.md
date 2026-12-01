# Wallet Core

A digital wallet REST API built with Java 17 and Spring Boot 3.2.5. It demonstrates a layered design, rich domain rules, transactional persistence, failure auditing, and database locking for concurrent wallet operations.

## System Architecture & Layered Design

```text
HTTP Client
    |
    v
REST API (WalletController, DTO validation, exception mapping)
    |
    v
Application Service (WalletService, WalletOperationService)
    |
    v
Rich Domain (Wallet, Money, Transaction)
    |
    v
Persistence Adapter (domain <-> JPA entity mapping)
    |
    v
Spring Data JPA
    |
    v
MySQL 8
```

- **Failure audit:** `TransactionAuditService.recordFailedTransaction(...)` writes failed withdrawal/transfer records with `Propagation.REQUIRES_NEW`. It runs through a separate Spring bean, so the audit can commit independently after the business operation rolls back.
- **Concurrency control:** withdrawals and transfers load wallet rows with `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`). Transfers acquire both wallet locks in ascending wallet-ID order to reduce deadlock risk when transfers cross.
- **Business invariants:** money uses `BigDecimal`; domain rules reject non-positive amounts, overdrafts, inactive wallets, currency mismatches, and self-transfers.

## Database ERD

Hibernate uses `ddl-auto=update` to create the mapped tables and add mapped columns such as `transactions.failure_reason` when the application starts. The SQL reference is `src/main/resources/db/schema.sql`.

```mermaid
erDiagram
    WALLETS {
        VARCHAR wallet_id PK "VARCHAR(36), NOT NULL"
        VARCHAR customer_id "VARCHAR(50), NOT NULL"
        DECIMAL balance "DECIMAL(19,2), NOT NULL"
        VARCHAR currency "VARCHAR(10), NOT NULL"
        VARCHAR status "VARCHAR(20), NOT NULL"
        TIMESTAMP created_at "NOT NULL"
    }

    TRANSACTIONS {
        VARCHAR transaction_id PK "VARCHAR(36), NOT NULL"
        VARCHAR source_wallet_id FK "VARCHAR(36), NULL"
        VARCHAR destination_wallet_id FK "VARCHAR(36), NULL"
        DECIMAL amount "DECIMAL(19,2), NOT NULL"
        VARCHAR currency "VARCHAR(10), NOT NULL"
        VARCHAR type "VARCHAR(20), NOT NULL"
        VARCHAR status "VARCHAR(20), NOT NULL"
        VARCHAR failure_reason "VARCHAR(1024), NULL"
        TIMESTAMP created_at "NOT NULL"
    }

    WALLETS o|--o{ TRANSACTIONS : source_wallet
    WALLETS o|--o{ TRANSACTIONS : destination_wallet
```

`wallets.wallet_id` is the primary key. `transactions.transaction_id` is the primary key; its source and destination IDs are nullable foreign keys to `wallets.wallet_id`. Enum values are stored as strings. `failure_reason` contains the reason for a failed operation when available.

## API Documentation

Base URL: `http://localhost:8080`. All request bodies use JSON. IDs and timestamps below are illustrative.

| Method | URI | Request JSON | Response JSON | HTTP status |
|---|---|---|---|---|
| `POST` | `/api/wallets` | `{"customerId":"CUSTOMER-001","currency":"VND"}` | `{"walletId":"wallet-uuid","customerId":"CUSTOMER-001","balance":0.00,"currency":"VND","status":"ACTIVE","createdAt":"2026-12-01T10:00:00"}` | `201`; `400` invalid input |
| `GET` | `/api/wallets/{walletId}` | — | `{"walletId":"wallet-uuid","customerId":"CUSTOMER-001","balance":500000.00,"currency":"VND","status":"ACTIVE","createdAt":"2026-12-01T10:00:00"}` | `200`; `404` unknown wallet |
| `POST` | `/api/wallets/{walletId}/deposit` | `{"amount":500000,"currency":"VND"}` | `{"transactionId":"transaction-uuid","sourceWalletId":null,"destinationWalletId":"wallet-uuid","amount":500000.00,"currency":"VND","type":"DEPOSIT","status":"SUCCESS","failureReason":null,"createdAt":"2026-12-01T10:05:00"}` | `200`; `400`, `404`, `409` |
| `POST` | `/api/wallets/{walletId}/withdraw` | `{"amount":50000,"currency":"VND"}` | `{"transactionId":"transaction-uuid","sourceWalletId":"wallet-uuid","destinationWalletId":null,"amount":50000.00,"currency":"VND","type":"WITHDRAW","status":"SUCCESS","failureReason":null,"createdAt":"2026-12-01T10:06:00"}` | `200`; `400`, `404`, `409` |
| `POST` | `/api/wallets/{walletId}/transfer` | `{"destinationWalletId":"destination-uuid","amount":20000,"currency":"VND"}` | `{"transactionId":"transaction-uuid","sourceWalletId":"wallet-uuid","destinationWalletId":"destination-uuid","amount":20000.00,"currency":"VND","type":"TRANSFER","status":"SUCCESS","failureReason":null,"createdAt":"2026-12-01T10:07:00"}` | `200`; `400`, `404`, `409` |
| `GET` | `/api/wallets/{walletId}/transactions` | — | `[{"transactionId":"transaction-uuid","sourceWalletId":null,"destinationWalletId":"wallet-uuid","amount":500000.00,"currency":"VND","type":"DEPOSIT","status":"SUCCESS","failureReason":null,"createdAt":"2026-12-01T10:05:00"}]` | `200`; `404` unknown wallet |

Error responses have the shape `{"code":"...","message":"...","timestamp":"2026-12-01T10:08:00"}`. `400 Bad Request` covers validation and business-rule failures; `404 Not Found` means the requested wallet does not exist; `409 Conflict` is returned for an inactive wallet.

## Quick Start

### Option 1: Docker Compose

Requirements: Git and Docker with the Compose plugin. The Compose defaults work without a pre-created database or tables: MySQL initializes `wallet_core`, and Hibernate creates/updates the mapped schema when the API starts.

```bash
git clone https://github.com/dangtrungghieu/Backend-Wallet-Core.git
cd Backend-Wallet-Core
docker compose up -d --build
```

The API is available at `http://localhost:8080`; MySQL is available on host port `3307`. Compose waits for the MySQL health check, and the API container uses `restart: on-failure`. Follow startup with `docker compose logs -f wallet-app`, and stop containers with `docker compose down`. The named volume `wallet-mysql-data` preserves database data.

To customize Compose settings, copy `.env.example` to `.env` and edit the values before starting:

```bash
cp .env.example .env
```

The checked-in defaults are for local development only; set a strong password outside a local/demo environment.

### Option 2: Local Maven + MySQL

Requirements: JDK 17, Maven 3.x, and MySQL 8. Start MySQL locally and create the database once:

```sql
CREATE DATABASE wallet_core;
```

The defaults in `src/main/resources/application.properties` connect to `localhost:3306` as `root` with an empty password. Set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` to override them, then run:

```bash
mvn spring-boot:run
```

Run the complete unit and integration test suite with:

```bash
mvn test
```

The integration tests use the configured MySQL database and clean up their test records; make sure that database is running before invoking the full suite.

## Project Structure

```text
src/
├── main/
│   ├── java/com/company/wallet/
│   │   ├── api/                 # Controllers, DTOs, exception handler
│   │   ├── domain/              # Money, Wallet, Transaction and enums
│   │   ├── infrastructure/
│   │   │   └── persistence/     # JPA entities and repository adapters
│   │   ├── repository/          # Repository ports and in-memory adapters
│   │   └── service/             # Application and transactional services
│   └── resources/
│       ├── application.properties
│       └── db/schema.sql
└── test/java/com/company/wallet/
    ├── api/controller/          # REST integration tests
    └── service/                 # Service and concurrency tests
```
