CREATE TABLE IF NOT EXISTS wallets(
    wallet_id   VARCHAR(36) PRIMARY KEY,
    customer_id VARCHAR(50)    NOT NULL,
    balance     DECIMAL(19, 2) NOT NULL DEFAULT 0.00 CHECK (balance >= 0),
    currency    VARCHAR(10)    NOT NULL,
    status      VARCHAR(20)    NOT NULL,
    created_at  TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS transactions(
    transaction_id        VARCHAR(36) PRIMARY KEY,
    source_wallet_id      VARCHAR(36),
    destination_wallet_id VARCHAR(36),
    amount                DECIMAL(19, 2) NOT NULL,
    currency              VARCHAR(10)    NOT NULL,
    type                  VARCHAR(20)    NOT NULL,
    status                VARCHAR(20)    NOT NULL,
    failure_reason        VARCHAR(1024) NULL,
    created_at            TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_transaction_amount
    CHECK (amount >= 0 AND (amount > 0 OR status = 'FAILED')),
    CONSTRAINT fk_transactions_source_wallet
        FOREIGN KEY (source_wallet_id) REFERENCES wallets (wallet_id),
    CONSTRAINT fk_transactions_destination_wallet
        FOREIGN KEY (destination_wallet_id) REFERENCES wallets (wallet_id)
);