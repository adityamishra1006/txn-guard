-- Enable UUID generation
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ============================================
-- USERS
-- ============================================
CREATE TABLE users (
                       id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                       name VARCHAR(100) NOT NULL,
                       email VARCHAR(255) NOT NULL UNIQUE,
                       password_hash VARCHAR(255) NOT NULL,
                       role VARCHAR(20) NOT NULL DEFAULT 'USER',
                       created_at TIMESTAMP NOT NULL DEFAULT now()
);
-- ============================================
-- WALLETS
-- ============================================
CREATE TABLE wallets (
                         id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                         user_id UUID NOT NULL UNIQUE REFERENCES users(id),
                         currency VARCHAR(10) NOT NULL DEFAULT 'INR',
                         balance NUMERIC(19,2) NOT NULL DEFAULT 0,
                         version INTEGER NOT NULL DEFAULT 0,
                         created_at TIMESTAMP NOT NULL DEFAULT now(),
                         CONSTRAINT chk_balance_non_negative CHECK (balance >= 0)
);

-- ============================================
-- TRANSACTIONS
-- ============================================
CREATE TABLE transactions (
                              id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                              source_wallet_id UUID REFERENCES wallets(id),
                              dest_wallet_id UUID REFERENCES wallets(id),
                              original_transaction_id UUID REFERENCES transactions(id),
                              type VARCHAR(20) NOT NULL,
                              status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                              amount NUMERIC(19,2) NOT NULL CHECK (amount > 0),
                              created_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_transactions_source_wallet ON transactions(source_wallet_id);
CREATE INDEX idx_transactions_dest_wallet ON transactions(dest_wallet_id);
CREATE INDEX idx_transactions_created_at ON transactions(created_at);

-- ============================================
-- LEDGER ENTRIES (double-entry bookkeeping)
-- ============================================
CREATE TABLE ledger_entries (
                                id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                transaction_id UUID NOT NULL REFERENCES transactions(id),
                                wallet_id UUID NOT NULL REFERENCES wallets(id),
                                entry_type VARCHAR(10) NOT NULL CHECK (entry_type IN ('DEBIT', 'CREDIT')),
                                amount NUMERIC(19,2) NOT NULL CHECK (amount > 0),
                                created_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_ledger_transaction ON ledger_entries(transaction_id);
CREATE INDEX idx_ledger_wallet ON ledger_entries(wallet_id);

-- ============================================
-- IDEMPOTENCY KEYS
-- ============================================
CREATE TABLE idempotency_keys (
                                  key VARCHAR(255) PRIMARY KEY,
                                  transaction_id UUID REFERENCES transactions(id),
                                  request_hash VARCHAR(64),
                                  response_snapshot TEXT,
                                  created_at TIMESTAMP NOT NULL DEFAULT now()
);

-- ============================================
-- AUDIT LOGS
-- ============================================
CREATE TABLE audit_logs (
                            id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                            user_id UUID REFERENCES users(id),
                            action VARCHAR(100) NOT NULL,
                            details TEXT,
                            created_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_user ON audit_logs(user_id);
-- ============================================
-- OUTBOX EVENTS
-- ============================================
CREATE TABLE outbox_events (

    -- Unique Outbox Event ID
                               id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Business entity that generated the event
                               aggregate_type VARCHAR(50) NOT NULL,

    -- ID of the business entity (e.g., Transaction ID)
                               aggregate_id UUID NOT NULL,

    -- Event type
                               event_type VARCHAR(100) NOT NULL,

    -- Complete event payload stored as JSON
                               payload JSONB NOT NULL,

    -- Publishing status
                               status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    -- Number of publishing attempts
                               retry_count INTEGER NOT NULL DEFAULT 0
                                   CHECK (retry_count >= 0),

    -- Audit fields
                               created_at TIMESTAMP NOT NULL DEFAULT now(),

                               published_at TIMESTAMP
);

-- Pending events are queried most frequently
CREATE INDEX idx_outbox_status
    ON outbox_events(status);

-- Process oldest events first
CREATE INDEX idx_outbox_created_at
    ON outbox_events(created_at);

-- Search events for a particular aggregate
CREATE INDEX idx_outbox_aggregate
    ON outbox_events(aggregate_type, aggregate_id);