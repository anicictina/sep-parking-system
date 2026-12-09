ALTER TABLE payment_transactions
    ADD COLUMN checkout_token VARCHAR(64) NOT NULL UNIQUE
        CHECK (length(btrim(checkout_token)) >= 32),
    ADD COLUMN stan VARCHAR(40) UNIQUE,
    ADD COLUMN psp_timestamp TIMESTAMPTZ,
    ADD COLUMN payment_id VARCHAR(80) UNIQUE,
    ADD COLUMN payment_url VARCHAR(2048),
    ADD COLUMN global_transaction_id VARCHAR(80),
    ADD COLUMN acquirer_timestamp TIMESTAMPTZ,
    ADD COLUMN callback_delivered_at TIMESTAMPTZ,
    ADD COLUMN expires_at TIMESTAMPTZ NOT NULL,
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL;

ALTER TABLE payment_transactions DROP CONSTRAINT payment_transactions_status_check;
ALTER TABLE payment_transactions
    ADD CONSTRAINT payment_transactions_status_check CHECK (status IN (
        'PENDING', 'SUCCEEDED', 'FAILED', 'CANCELED', 'ERROR', 'EXPIRED'
    ));

ALTER TABLE audit_events DROP CONSTRAINT audit_events_event_type_check;
ALTER TABLE audit_events
    ADD CONSTRAINT audit_events_event_type_check CHECK (event_type IN (
        'LOGIN', 'PASSWORD_CHANGE', 'MERCHANT_REGISTRATION', 'PAYMENT_METHOD_CHANGE',
        'INTEGRATION_KEY_CHANGE', 'ACCESS_DENIED', 'PAYMENT_TRANSACTION_UPDATE'
    ));
