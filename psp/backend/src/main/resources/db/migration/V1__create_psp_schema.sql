CREATE TABLE merchants (
    id UUID PRIMARY KEY,
    name VARCHAR(160) NOT NULL CHECK (length(btrim(name)) > 0),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE portal_users (
    id UUID PRIMARY KEY,
    merchant_id UUID REFERENCES merchants (id),
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(24) NOT NULL CHECK (role IN ('SUPER_ADMIN', 'MERCHANT_USER')),
    status VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE', 'DISABLED')),
    must_change_password BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_portal_users_email CHECK (email <> '' AND email = lower(btrim(email))),
    CONSTRAINT ck_portal_users_password_hash
        CHECK (password_hash ~ '^[{]bcrypt[}][$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$'),
    CONSTRAINT ck_portal_users_merchant_role CHECK (
        (role = 'SUPER_ADMIN' AND merchant_id IS NULL)
        OR (role = 'MERCHANT_USER' AND merchant_id IS NOT NULL)
    )
);
CREATE INDEX ix_portal_users_merchant ON portal_users (merchant_id);

CREATE TABLE payment_methods (
    id UUID PRIMARY KEY,
    code VARCHAR(16) NOT NULL UNIQUE CHECK (code IN ('CARD', 'QR', 'PAYPAL', 'CRYPTO')),
    available BOOLEAN NOT NULL
);

CREATE TABLE merchant_payment_methods (
    id UUID PRIMARY KEY,
    merchant_id UUID NOT NULL REFERENCES merchants (id),
    payment_method_id UUID NOT NULL REFERENCES payment_methods (id),
    active BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_merchant_payment_methods_pair UNIQUE (merchant_id, payment_method_id)
);
CREATE INDEX ix_merchant_payment_methods_method ON merchant_payment_methods (payment_method_id);

CREATE TABLE merchant_integrations (
    id UUID PRIMARY KEY,
    merchant_id UUID NOT NULL UNIQUE REFERENCES merchants (id),
    api_key_id VARCHAR(80) NOT NULL UNIQUE CHECK (length(btrim(api_key_id)) > 0),
    api_key_hash VARCHAR(64) NOT NULL CHECK (api_key_hash ~ '^[0-9a-f]{64}$'),
    status VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE', 'REVOKED')),
    callback_url VARCHAR(2048) NOT NULL,
    success_url VARCHAR(2048) NOT NULL,
    failed_url VARCHAR(2048) NOT NULL,
    error_url VARCHAR(2048) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE audit_events (
    id UUID PRIMARY KEY,
    actor_user_id UUID REFERENCES portal_users (id),
    merchant_id UUID REFERENCES merchants (id),
    event_type VARCHAR(40) NOT NULL CHECK (event_type IN (
        'LOGIN', 'PASSWORD_CHANGE', 'MERCHANT_REGISTRATION', 'PAYMENT_METHOD_CHANGE', 'INTEGRATION_KEY_CHANGE'
    )),
    outcome VARCHAR(16) NOT NULL CHECK (outcome IN ('SUCCESS', 'FAILURE', 'DENIED')),
    correlation_id UUID,
    occurred_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_audit_events_actor_time ON audit_events (actor_user_id, occurred_at DESC);
CREATE INDEX ix_audit_events_merchant_time ON audit_events (merchant_id, occurred_at DESC);

CREATE TABLE payment_transactions (
    id UUID PRIMARY KEY,
    merchant_id UUID NOT NULL REFERENCES merchants (id),
    payment_method_id UUID REFERENCES payment_methods (id),
    merchant_order_id VARCHAR(128) NOT NULL CHECK (length(btrim(merchant_order_id)) > 0),
    amount NUMERIC(19, 4) NOT NULL CHECK (amount > 0 AND amount <> 'NaN'::numeric),
    currency VARCHAR(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'CANCELED', 'ERROR')),
    merchant_timestamp TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_payment_transactions_merchant_order UNIQUE (merchant_id, merchant_order_id),
    CONSTRAINT fk_payment_transactions_subscription FOREIGN KEY (merchant_id, payment_method_id)
        REFERENCES merchant_payment_methods (merchant_id, payment_method_id)
);
CREATE INDEX ix_payment_transactions_method ON payment_transactions (payment_method_id);
CREATE INDEX ix_payment_transactions_merchant_method ON payment_transactions (merchant_id, payment_method_id);
