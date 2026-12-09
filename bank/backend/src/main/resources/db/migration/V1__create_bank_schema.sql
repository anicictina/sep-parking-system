CREATE TABLE bank_merchants (
    id UUID PRIMARY KEY,
    merchant_id VARCHAR(80) NOT NULL UNIQUE CHECK (length(btrim(merchant_id)) > 0),
    hmac_secret VARCHAR(255) NOT NULL CHECK (length(btrim(hmac_secret)) > 0),
    display_name VARCHAR(160) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    owner_name VARCHAR(160) NOT NULL CHECK (length(btrim(owner_name)) > 0),
    balance NUMERIC(19, 4) NOT NULL CHECK (balance >= 0),
    currency VARCHAR(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE cards (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES accounts (id),
    pan_hash VARCHAR(64) NOT NULL UNIQUE CHECK (pan_hash ~ '^[0-9a-f]{64}$'),
    pan_last4 VARCHAR(4) NOT NULL CHECK (pan_last4 ~ '^[0-9]{4}$'),
    brand VARCHAR(16) NOT NULL CHECK (brand IN ('VISA', 'MASTERCARD', 'AMEX', 'DINA')),
    expiry_month SMALLINT NOT NULL CHECK (expiry_month BETWEEN 1 AND 12),
    expiry_year SMALLINT NOT NULL CHECK (expiry_year BETWEEN 2000 AND 2099),
    cvv_hash VARCHAR(64) NOT NULL CHECK (cvv_hash ~ '^[0-9a-f]{64}$'),
    holder_name VARCHAR(26) NOT NULL CHECK (length(btrim(holder_name)) > 0),
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_cards_account ON cards (account_id);

CREATE TABLE payment_requests (
    id UUID PRIMARY KEY,
    bank_merchant_id UUID NOT NULL REFERENCES bank_merchants (id),
    stan VARCHAR(40) NOT NULL UNIQUE,
    psp_timestamp TIMESTAMPTZ NOT NULL,
    payment_id VARCHAR(64) NOT NULL UNIQUE CHECK (length(btrim(payment_id)) >= 32),
    amount NUMERIC(19, 4) NOT NULL CHECK (amount > 0 AND amount <> 'NaN'::numeric),
    currency VARCHAR(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'EXPIRED')),
    attempt_used BOOLEAN NOT NULL,
    card_id UUID REFERENCES cards (id),
    card_last4 VARCHAR(4),
    card_brand VARCHAR(16),
    global_transaction_id UUID,
    acquirer_timestamp TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_payment_requests_merchant ON payment_requests (bank_merchant_id);
