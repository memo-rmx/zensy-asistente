--liquibase formatted sql

--changeset zensy-bolivia:004-phase1-2-zensy-wallet-pay-and-b2b
CREATE TABLE IF NOT EXISTS bolivia_ai.zensy_linked_wallet_account (
    user_id VARCHAR(64) PRIMARY KEY,
    zensy_account_id VARCHAR(64) NOT NULL,
    zensy_sub VARCHAR(128) NOT NULL,
    holder_full_name VARCHAR(140) NOT NULL,
    holder_nit VARCHAR(32) NOT NULL,
    kyc_tier VARCHAR(32) NOT NULL DEFAULT 'TIER_2_VERIFIED',
    bob_balance_micros BIGINT NOT NULL,
    usd_balance_micros BIGINT NOT NULL,
    fx_bob_per_usd_micros BIGINT NOT NULL,
    balance_locks_bob_micros BIGINT NOT NULL DEFAULT 0,
    source_mode VARCHAR(32) NOT NULL DEFAULT 'ZENSY_LINKED_SQL',
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_zensy_wallet_bob_non_negative CHECK (bob_balance_micros >= 0),
    CONSTRAINT chk_zensy_wallet_usd_non_negative CHECK (usd_balance_micros >= 0),
    CONSTRAINT chk_zensy_wallet_fx_positive CHECK (fx_bob_per_usd_micros > 0),
    CONSTRAINT chk_zensy_wallet_locks_non_negative CHECK (balance_locks_bob_micros >= 0)
);

CREATE INDEX IF NOT EXISTS idx_zensy_wallet_sub
    ON bolivia_ai.zensy_linked_wallet_account(zensy_sub);

CREATE TABLE IF NOT EXISTS bolivia_ai.assistant_checkout_settlement (
    checkout_id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(96) NOT NULL UNIQUE,
    origin_card_kind VARCHAR(48) NOT NULL,
    title_es VARCHAR(180) NOT NULL,
    merchant_id VARCHAR(64) NOT NULL,
    merchant_legal_name VARCHAR(160) NOT NULL,
    merchant_nit VARCHAR(32) NOT NULL,
    buyer_nit VARCHAR(32) NOT NULL,
    buyer_razon_social VARCHAR(140) NOT NULL,
    amount_bob_minor BIGINT NOT NULL,
    funding_source VARCHAR(32) NOT NULL DEFAULT 'ZENSY_BOB',
    debited_usd_minor BIGINT,
    cod_trans_comercio VARCHAR(96) NOT NULL,
    id_qr VARCHAR(96) NOT NULL,
    emvco_qr_payload VARCHAR(1024) NOT NULL,
    signed_deeplink_url VARCHAR(1024) NOT NULL,
    challenge_id VARCHAR(64) NOT NULL,
    p256_digest_sha256 VARCHAR(64) NOT NULL,
    rail_stage VARCHAR(40) NOT NULL DEFAULT 'NOT_SENT',
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    siat_invoice_id VARCHAR(64),
    siat_cuf VARCHAR(128),
    outbox_id VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    settled_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_checkout_amount_positive CHECK (amount_bob_minor > 0),
    CONSTRAINT chk_checkout_status CHECK (
        status IN ('CREATED', 'AUTHORIZED_PROCESSING', 'SETTLED', 'EXTERNAL_QR_READY', 'FAILED')
    )
);

CREATE INDEX IF NOT EXISTS idx_checkout_user_created
    ON bolivia_ai.assistant_checkout_settlement(user_id, created_at);

CREATE TABLE IF NOT EXISTS bolivia_ai.agent_conversation_state_checkpoint (
    user_id VARCHAR(64) PRIMARY KEY,
    city VARCHAR(16) NOT NULL,
    active_perks_json VARCHAR(512) NOT NULL,
    active_items_json VARCHAR(4096) NOT NULL,
    last_card_kind VARCHAR(48) NOT NULL,
    active_channel_constraint VARCHAR(32) NOT NULL,
    recent_turns_json VARCHAR(4096) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS bolivia_ai.b2b_settlement_outbox (
    outbox_id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    partner_code VARCHAR(40) NOT NULL,
    idempotency_key VARCHAR(96) NOT NULL UNIQUE,
    amount_bob_micros BIGINT NOT NULL,
    payload_json VARCHAR(4096) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    upstream_ref VARCHAR(128),
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_outbox_amount_positive CHECK (amount_bob_micros > 0),
    CONSTRAINT chk_outbox_status CHECK (
        status IN ('PENDING', 'DISPATCHED', 'CONFIRMED', 'TECNICO_ASIGNADO', 'EN_CAMINO', 'COMPLETADO', 'FAILED')
    )
);

CREATE INDEX IF NOT EXISTS idx_outbox_status_partner
    ON bolivia_ai.b2b_settlement_outbox(status, partner_code);

CREATE TABLE IF NOT EXISTS bolivia_ai.b2b_partner_catalog_sku (
    partner_id VARCHAR(48) NOT NULL,
    city VARCHAR(16) NOT NULL,
    sku VARCHAR(64) NOT NULL,
    title_es VARCHAR(200) NOT NULL,
    category_es VARCHAR(80) NOT NULL,
    vertical VARCHAR(40) NOT NULL,
    price_minor BIGINT NOT NULL,
    delivery_fee_minor BIGINT NOT NULL,
    in_stock BOOLEAN NOT NULL DEFAULT TRUE,
    branch_label_es VARCHAR(120) NOT NULL,
    official_url VARCHAR(512) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (partner_id, city, sku),
    CONSTRAINT chk_b2b_sku_price_positive CHECK (price_minor > 0),
    CONSTRAINT chk_b2b_sku_delivery_non_negative CHECK (delivery_fee_minor >= 0)
);

CREATE INDEX IF NOT EXISTS idx_b2b_catalog_partner_city
    ON bolivia_ai.b2b_partner_catalog_sku(partner_id, city);

CREATE TABLE IF NOT EXISTS bolivia_ai.scheduled_notification_dispatch (
    dispatch_id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    kind VARCHAR(40) NOT NULL,
    channel VARCHAR(32) NOT NULL,
    target_masked VARCHAR(80) NOT NULL,
    template_name VARCHAR(80) NOT NULL,
    message_preview_es VARCHAR(512) NOT NULL,
    scheduled_for TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    provider_message_id VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    dispatched_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_notif_status CHECK (
        status IN ('SCHEDULED', 'SENT_LIVE', 'SENT_SIMULATED', 'FAILED')
    )
);

CREATE INDEX IF NOT EXISTS idx_notif_user_status
    ON bolivia_ai.scheduled_notification_dispatch(user_id, status);

--rollback DROP TABLE IF EXISTS bolivia_ai.scheduled_notification_dispatch;
--rollback DROP TABLE IF EXISTS bolivia_ai.b2b_partner_catalog_sku;
--rollback DROP TABLE IF EXISTS bolivia_ai.b2b_settlement_outbox;
--rollback DROP TABLE IF EXISTS bolivia_ai.agent_conversation_state_checkpoint;
--rollback DROP TABLE IF EXISTS bolivia_ai.assistant_checkout_settlement;
--rollback DROP TABLE IF EXISTS bolivia_ai.zensy_linked_wallet_account;
