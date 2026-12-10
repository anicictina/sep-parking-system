-- Spec. "2. Plaćanje QR kodom": IPS QR payments, payee accounts and the customer's mobile banking app.

ALTER TABLE accounts
    ADD COLUMN account_number VARCHAR(18) UNIQUE CHECK (account_number ~ '^[0-9]{18}$');

ALTER TABLE bank_merchants
    ADD COLUMN payee_account_id UUID REFERENCES accounts (id);

ALTER TABLE payment_requests
    ADD COLUMN channel VARCHAR(8) NOT NULL DEFAULT 'CARD' CHECK (channel IN ('CARD', 'QR')),
    ADD COLUMN qr_reference VARCHAR(25) UNIQUE,
    ADD COLUMN qr_payload VARCHAR(512),
    ADD COLUMN settlement_amount NUMERIC(19, 4) CHECK (settlement_amount > 0),
    ADD COLUMN exchange_rate NUMERIC(19, 6) CHECK (exchange_rate > 0),
    ADD COLUMN payee_account_id UUID REFERENCES accounts (id),
    ADD COLUMN payer_account_id UUID REFERENCES accounts (id),
    ADD CONSTRAINT payment_requests_qr_fields_check CHECK (
        channel <> 'QR' OR (qr_reference IS NOT NULL AND qr_payload IS NOT NULL
            AND settlement_amount IS NOT NULL AND exchange_rate IS NOT NULL AND payee_account_id IS NOT NULL)
    );
ALTER TABLE payment_requests ALTER COLUMN channel DROP DEFAULT;
CREATE INDEX ix_payment_requests_payer ON payment_requests (payer_account_id);

CREATE TABLE bank_users (
    id UUID PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE CHECK (username ~ '^[a-z0-9._-]{3,64}$'),
    password_hash VARCHAR(100) NOT NULL,
    full_name VARCHAR(160) NOT NULL CHECK (length(btrim(full_name)) > 0),
    account_id UUID NOT NULL REFERENCES accounts (id),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE mobile_sessions (
    id UUID PRIMARY KEY,
    token_hash VARCHAR(64) NOT NULL UNIQUE CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    bank_user_id UUID NOT NULL REFERENCES bank_users (id) ON DELETE CASCADE,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_mobile_sessions_user ON mobile_sessions (bank_user_id);
