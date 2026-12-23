CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(100) NOT NULL,
    role          VARCHAR(16)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE refresh_tokens (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id)
);

-- A SYSTEM wallet (the treasury) has no owner and may go negative: its balance is
-- the money issued to users, so all balances together always add up to zero.
CREATE TABLE wallets (
    id            BIGINT         NOT NULL AUTO_INCREMENT,
    wallet_number VARCHAR(12)    NOT NULL,
    owner_id      BIGINT         NULL,
    type          VARCHAR(16)    NOT NULL,
    status        VARCHAR(16)    NOT NULL,
    balance       DECIMAL(19, 2) NOT NULL,
    created_at    DATETIME(6)    NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_wallets_number UNIQUE (wallet_number),
    CONSTRAINT uk_wallets_owner UNIQUE (owner_id),
    CONSTRAINT fk_wallets_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT ck_wallets_balance CHECK (type = 'SYSTEM' OR balance >= 0)
);

CREATE TABLE transfers (
    id             BIGINT         NOT NULL AUTO_INCREMENT,
    reference      VARCHAR(36)    NOT NULL,
    type           VARCHAR(16)    NOT NULL,
    status         VARCHAR(16)    NOT NULL,
    from_wallet_id BIGINT         NOT NULL,
    to_wallet_id   BIGINT         NOT NULL,
    amount         DECIMAL(19, 2) NOT NULL,
    note           VARCHAR(140)   NULL,
    initiated_by   BIGINT         NOT NULL,
    reversal_of_id BIGINT         NULL,
    created_at     DATETIME(6)    NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_transfers_reference UNIQUE (reference),
    CONSTRAINT uk_transfers_reversal UNIQUE (reversal_of_id),
    CONSTRAINT fk_transfers_from FOREIGN KEY (from_wallet_id) REFERENCES wallets (id),
    CONSTRAINT fk_transfers_to FOREIGN KEY (to_wallet_id) REFERENCES wallets (id),
    CONSTRAINT fk_transfers_user FOREIGN KEY (initiated_by) REFERENCES users (id),
    CONSTRAINT fk_transfers_reversal FOREIGN KEY (reversal_of_id) REFERENCES transfers (id),
    CONSTRAINT ck_transfers_amount CHECK (amount > 0),
    INDEX ix_transfers_created (created_at, id)
);

-- Append-only. Every transfer writes exactly one DEBIT and one CREDIT row.
CREATE TABLE ledger_entries (
    id                     BIGINT         NOT NULL AUTO_INCREMENT,
    transfer_id            BIGINT         NOT NULL,
    wallet_id              BIGINT         NOT NULL,
    counterparty_wallet_id BIGINT         NOT NULL,
    direction              VARCHAR(8)     NOT NULL,
    amount                 DECIMAL(19, 2) NOT NULL,
    balance_after          DECIMAL(19, 2) NOT NULL,
    created_at             DATETIME(6)    NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_ledger_transfer_direction UNIQUE (transfer_id, direction),
    CONSTRAINT fk_ledger_transfer FOREIGN KEY (transfer_id) REFERENCES transfers (id),
    -- Serves the statement query: one wallet, newest first, optional date range.
    INDEX ix_ledger_wallet_created (wallet_id, created_at, id),
    CONSTRAINT fk_ledger_wallet FOREIGN KEY (wallet_id) REFERENCES wallets (id),
    CONSTRAINT fk_ledger_counterparty FOREIGN KEY (counterparty_wallet_id) REFERENCES wallets (id)
);

CREATE TABLE idempotency_records (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    user_id      BIGINT      NOT NULL,
    idem_key     VARCHAR(64) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    transfer_id  BIGINT      NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_idempotency_user_key UNIQUE (user_id, idem_key),
    CONSTRAINT fk_idempotency_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_idempotency_transfer FOREIGN KEY (transfer_id) REFERENCES transfers (id)
);

CREATE TABLE audit_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    actor_id   BIGINT       NOT NULL,
    action     VARCHAR(32)  NOT NULL,
    target     VARCHAR(64)  NOT NULL,
    detail     VARCHAR(255) NULL,
    created_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users (id),
    INDEX ix_audit_created (created_at, id)
);

INSERT INTO wallets (wallet_number, owner_id, type, status, balance, created_at)
VALUES ('PLTREASURY', NULL, 'SYSTEM', 'ACTIVE', 0.00, UTC_TIMESTAMP(6));
