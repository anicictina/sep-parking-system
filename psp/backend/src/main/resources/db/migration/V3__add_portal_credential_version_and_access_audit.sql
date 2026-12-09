ALTER TABLE portal_users
    ADD COLUMN credential_version BIGINT NOT NULL DEFAULT 0 CHECK (credential_version >= 0);

ALTER TABLE audit_events DROP CONSTRAINT audit_events_event_type_check;
ALTER TABLE audit_events
    ADD CONSTRAINT audit_events_event_type_check CHECK (event_type IN (
        'LOGIN', 'PASSWORD_CHANGE', 'MERCHANT_REGISTRATION', 'PAYMENT_METHOD_CHANGE',
        'INTEGRATION_KEY_CHANGE', 'ACCESS_DENIED'
    ));
