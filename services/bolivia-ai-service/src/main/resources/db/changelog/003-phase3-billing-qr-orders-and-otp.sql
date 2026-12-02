--liquibase formatted sql

--changeset zensy-bolivia:003-phase3-billing-qr-orders-and-otp
CREATE TABLE IF NOT EXISTS bolivia_ai.billing_qr_payment_order (
    order_id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    sku_code VARCHAR(40) NOT NULL,
    amount_bs_minor BIGINT NOT NULL,
    emvco_qr_payload VARCHAR(1024) NOT NULL,
    provider_qr_id VARCHAR(96) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING_PAYMENT',
    provider_tx_ref VARCHAR(128) UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    settled_at TIMESTAMP WITH TIME ZONE,
    redeemed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_billing_qr_amount_positive CHECK (amount_bs_minor > 0),
    CONSTRAINT chk_billing_qr_status CHECK (
        status IN ('PENDING_PAYMENT', 'SETTLED', 'EXPIRED', 'CANCELLED')
    )
);

CREATE INDEX IF NOT EXISTS idx_billing_qr_order_user
    ON bolivia_ai.billing_qr_payment_order(user_id);

CREATE TABLE IF NOT EXISTS bolivia_ai.operational_otp_challenge (
    normalized_target VARCHAR(160) PRIMARY KEY,
    salt VARCHAR(32) NOT NULL,
    code_sha256_hex VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    fail_count INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_otp_fail_count_non_negative CHECK (fail_count >= 0)
);

CREATE TABLE IF NOT EXISTS bolivia_ai.microproxy_enrolled_device (
    device_key_id VARCHAR(64) PRIMARY KEY,
    owner_user_id VARCHAR(64) NOT NULL,
    public_key_spki VARCHAR(1024) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_microproxy_device_owner
    ON bolivia_ai.microproxy_enrolled_device(owner_user_id);

--rollback DROP TABLE IF EXISTS bolivia_ai.microproxy_enrolled_device;
--rollback DROP TABLE IF EXISTS bolivia_ai.operational_otp_challenge;
--rollback DROP TABLE IF EXISTS bolivia_ai.billing_qr_payment_order;
