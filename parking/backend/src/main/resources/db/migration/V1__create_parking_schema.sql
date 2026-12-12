CREATE TABLE app_users (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE', 'DISABLED')),
    credential_version BIGINT NOT NULL DEFAULT 0 CHECK (credential_version >= 0),
    notify_minutes_before_expiry INTEGER NOT NULL DEFAULT 5 CHECK (notify_minutes_before_expiry > 0),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_app_users_email CHECK (email <> '' AND email = lower(btrim(email))),
    CONSTRAINT ck_app_users_password_hash
        CHECK (password_hash ~ '^[{]bcrypt[}][$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$')
);

CREATE TABLE vehicles (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users (id),
    license_plate VARCHAR(16) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_vehicles_license_plate
        CHECK (license_plate = upper(btrim(license_plate)) AND length(btrim(license_plate)) > 0),
    CONSTRAINT uq_vehicles_user_plate UNIQUE (user_id, license_plate)
);
CREATE INDEX ix_vehicles_user ON vehicles (user_id);

-- Pravila produzenja (max_extensions, extensions_allowed) su pripremljena za KO fazu; za KT1 se samo citaju.
CREATE TABLE parking_zones (
    id UUID PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL CHECK (length(btrim(name)) > 0),
    currency VARCHAR(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    price_per_hour NUMERIC(19, 4) NOT NULL CHECK (price_per_hour > 0),
    min_duration_minutes INTEGER NOT NULL CHECK (min_duration_minutes > 0),
    max_duration_minutes INTEGER NOT NULL CHECK (max_duration_minutes >= min_duration_minutes),
    billing_start_time TIME NOT NULL,
    billing_end_time TIME NOT NULL,
    max_extensions INTEGER NOT NULL DEFAULT 0 CHECK (max_extensions >= 0),
    extensions_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE parking_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users (id),
    vehicle_id UUID NOT NULL REFERENCES vehicles (id),
    zone_id UUID NOT NULL REFERENCES parking_zones (id),
    status VARCHAR(20) NOT NULL
        CHECK (status IN ('PENDING_PAYMENT', 'ACTIVE', 'EXPIRED', 'CANCELED', 'PAYMENT_FAILED')),
    requested_duration_minutes INTEGER NOT NULL CHECK (requested_duration_minutes > 0),
    amount NUMERIC(19, 4) NOT NULL CHECK (amount > 0 AND amount <> 'NaN'::numeric),
    currency VARCHAR(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    starts_at TIMESTAMPTZ,
    ends_at TIMESTAMPTZ,
    extension_count INTEGER NOT NULL DEFAULT 0 CHECK (extension_count >= 0),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_parking_sessions_active_times CHECK (
        (status IN ('ACTIVE', 'EXPIRED') AND starts_at IS NOT NULL AND ends_at IS NOT NULL)
        OR (status IN ('PENDING_PAYMENT', 'CANCELED', 'PAYMENT_FAILED'))
    )
);
CREATE INDEX ix_parking_sessions_user ON parking_sessions (user_id);
CREATE INDEX ix_parking_sessions_vehicle ON parking_sessions (vehicle_id);
CREATE INDEX ix_parking_sessions_status_end ON parking_sessions (status, ends_at);

-- type = 'EXTENSION' je rezervisano za KO (produzenje parking sesije); KT1 koristi samo 'INITIAL'.
CREATE TABLE session_payments (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES parking_sessions (id),
    type VARCHAR(16) NOT NULL CHECK (type IN ('INITIAL', 'EXTENSION')),
    merchant_order_id VARCHAR(128) NOT NULL UNIQUE CHECK (length(btrim(merchant_order_id)) > 0),
    amount NUMERIC(19, 4) NOT NULL CHECK (amount > 0 AND amount <> 'NaN'::numeric),
    currency VARCHAR(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'CANCELED', 'ERROR', 'EXPIRED')),
    global_transaction_id VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_session_payments_session ON session_payments (session_id);
-- Tacno jedno INITIAL placanje po sesiji; vise EXTENSION redova je dozvoljeno (KO).
CREATE UNIQUE INDEX uq_session_payments_single_initial ON session_payments (session_id) WHERE type = 'INITIAL';
