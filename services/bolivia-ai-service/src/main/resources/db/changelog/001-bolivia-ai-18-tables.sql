--liquibase formatted sql

--changeset zensy-bolivia:001-bolivia-ai-18-tables
CREATE SCHEMA IF NOT EXISTS bolivia_ai;

CREATE TABLE bolivia_ai.hardware_signing_key (
    key_id VARCHAR(96) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    platform VARCHAR(32) NOT NULL,
    public_key_spki VARCHAR(1024) NOT NULL,
    attestation_verified BOOLEAN NOT NULL DEFAULT FALSE,
    enrolled_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_hw_key_user ON bolivia_ai.hardware_signing_key (user_id, enrolled_at);

CREATE TABLE bolivia_ai.verified_merchant_registry (
    merchant_id VARCHAR(64) NOT NULL,
    version INT NOT NULL,
    legal_name VARCHAR(160) NOT NULL,
    nit VARCHAR(32) NOT NULL,
    cod_eif VARCHAR(32) NOT NULL,
    cuenta_destino VARCHAR(64) NOT NULL,
    gateway_delegate VARCHAR(64),
    approved_by_1 VARCHAR(64) NOT NULL,
    approved_by_2 VARCHAR(64) NOT NULL,
    frozen BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (merchant_id, version),
    CONSTRAINT chk_4eyes_distinct CHECK (approved_by_1 <> approved_by_2)
);
CREATE INDEX idx_merchant_lookup ON bolivia_ai.verified_merchant_registry (cod_eif, cuenta_destino, frozen);

CREATE TABLE bolivia_ai.qr_vault_item (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    raw_qr_sha256 VARCHAR(64) NOT NULL,
    encrypted_raw_qr VARCHAR(4096) NOT NULL,
    qr_kind VARCHAR(40) NOT NULL,
    uso_unico BOOLEAN NOT NULL DEFAULT TRUE,
    state VARCHAR(32) NOT NULL,
    id_qr_provider VARCHAR(96),
    codigo_lectura VARCHAR(256),
    importe_minor BIGINT,
    cod_moneda VARCHAR(8),
    glosa VARCHAR(256),
    cod_eif VARCHAR(32),
    cuenta_destino_masked VARCHAR(64),
    cuenta_destino_hash VARCHAR(64),
    titular_destino VARCHAR(160),
    ci_destinatario VARCHAR(32),
    anti_quish_level VARCHAR(40) NOT NULL,
    anti_quish_reason VARCHAR(512) NOT NULL,
    source_hint VARCHAR(64) NOT NULL,
    user_note VARCHAR(256) NOT NULL DEFAULT '',
    expires_at TIMESTAMP WITH TIME ZONE,
    planner_commitment_id VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_qr_vault_user_state ON bolivia_ai.qr_vault_item (user_id, state, created_at);
CREATE INDEX idx_qr_vault_user_hash ON bolivia_ai.qr_vault_item (user_id, raw_qr_sha256);

CREATE TABLE bolivia_ai.dynamic_linking_challenge (
    challenge_id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    vault_item_id VARCHAR(64) NOT NULL,
    device_key_id VARCHAR(96) NOT NULL,
    canonical_json VARCHAR(2048) NOT NULL,
    digest_sha256 VARCHAR(64) NOT NULL,
    server_nonce VARCHAR(96) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    signature_verified BOOLEAN NOT NULL DEFAULT FALSE,
    consumed_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_dl_challenge_user ON bolivia_ai.dynamic_linking_challenge (user_id, vault_item_id);

CREATE TABLE bolivia_ai.qr_payment_execution_log (
    execution_id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    vault_item_id VARCHAR(64) NOT NULL,
    cod_trans_comercio VARCHAR(96) NOT NULL UNIQUE,
    codigo_lectura_hash VARCHAR(64) NOT NULL,
    id_trans_eif VARCHAR(96),
    id_trans_qrc VARCHAR(96),
    rail_stage VARCHAR(40) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_qr_exec_user_vault ON bolivia_ai.qr_payment_execution_log (user_id, vault_item_id);

CREATE TABLE bolivia_ai.siat_invoice_document (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    nit_emisor VARCHAR(32) NOT NULL,
    cuf VARCHAR(128) NOT NULL,
    numero_factura VARCHAR(32) NOT NULL,
    doc_kind VARCHAR(32) NOT NULL,
    issued_date DATE NOT NULL,
    total_minor BIGINT NOT NULL,
    rc_iva_base_minor BIGINT NOT NULL,
    credit_13_minor BIGINT NOT NULL,
    fiscal_state VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_siat_user_cuf UNIQUE (user_id, cuf)
);
CREATE INDEX idx_siat_user_date ON bolivia_ai.siat_invoice_document (user_id, issued_date);

CREATE TABLE bolivia_ai.siat_ledger_reconciliation_link (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    invoice_id VARCHAR(64) NOT NULL,
    planner_tx_id VARCHAR(64) NOT NULL,
    allocated_minor BIGINT NOT NULL,
    link_kind VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_siat_link_user_tx ON bolivia_ai.siat_ledger_reconciliation_link (user_id, planner_tx_id);

CREATE TABLE bolivia_ai.saved_biller_reference (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    ecosystem_key VARCHAR(40) NOT NULL,
    reference_masked VARCHAR(64) NOT NULL,
    alias VARCHAR(96) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE bolivia_ai.direct_expense_collection (
    id VARCHAR(64) PRIMARY KEY,
    admin_user_id VARCHAR(64) NOT NULL,
    kind VARCHAR(32) NOT NULL,
    beneficiary_merchant_id VARCHAR(64) NOT NULL,
    period_key VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE bolivia_ai.direct_expense_unit_request (
    id VARCHAR(64) PRIMARY KEY,
    collection_id VARCHAR(64) NOT NULL,
    opaque_unit_code VARCHAR(48) NOT NULL,
    amount_minor BIGINT NOT NULL,
    provider_qr_id VARCHAR(96),
    state VARCHAR(32) NOT NULL,
    reconciled_tx_ref VARCHAR(96)
);

CREATE TABLE bolivia_ai.pasanaku_calendar_notebook (
    id VARCHAR(64) PRIMARY KEY,
    creator_user_id VARCHAR(64) NOT NULL,
    group_alias VARCHAR(96) NOT NULL,
    turn_schedule_json VARCHAR(2048) NOT NULL,
    disclaimer_accepted_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE bolivia_ai.merchant_analytical_tag (
    planner_tx_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    view_scope VARCHAR(32) NOT NULL,
    daily_close_batch_id VARCHAR(64),
    PRIMARY KEY (user_id, planner_tx_id)
);

CREATE TABLE bolivia_ai.assisted_cart_order_evidence (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    merchant_id VARCHAR(64) NOT NULL,
    order_ref VARCHAR(96) NOT NULL,
    items_snapshot_json VARCHAR(2048) NOT NULL,
    shipping_minor BIGINT NOT NULL,
    total_minor BIGINT NOT NULL,
    resolved_id_qr VARCHAR(96),
    confirmation_hash VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL
);

CREATE TABLE bolivia_ai.public_tariff_catalog (
    id VARCHAR(64) PRIMARY KEY,
    sector VARCHAR(32) NOT NULL,
    provider VARCHAR(64) NOT NULL,
    city VARCHAR(64) NOT NULL,
    plan_name VARCHAR(128) NOT NULL,
    monthly_minor BIGINT NOT NULL,
    details_json VARCHAR(1024) NOT NULL,
    source_url VARCHAR(256) NOT NULL,
    verified_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE bolivia_ai.informative_card_radar (
    id VARCHAR(64) PRIMARY KEY,
    bank_code VARCHAR(32) NOT NULL,
    foreign_cap_usd_minor BIGINT NOT NULL,
    period_days INT NOT NULL,
    commission_bps INT NOT NULL,
    public_perks_summary VARCHAR(512) NOT NULL,
    asfi_tariff_date DATE NOT NULL
);

CREATE TABLE bolivia_ai.coarse_zone_aggregate_internal (
    zone_code VARCHAR(32) NOT NULL,
    period_month VARCHAR(16) NOT NULL,
    non_sensitive_category VARCHAR(48) NOT NULL,
    distinct_users INT NOT NULL,
    distinct_merchants INT NOT NULL,
    median_minor BIGINT NOT NULL,
    PRIMARY KEY (zone_code, period_month, non_sensitive_category),
    CONSTRAINT chk_k_anon_users CHECK (distinct_users >= 50),
    CONSTRAINT chk_k_anon_merchants CHECK (distinct_merchants >= 5)
);

CREATE TABLE bolivia_ai.granular_bolivia_consent (
    user_id VARCHAR(64) NOT NULL,
    purpose VARCHAR(48) NOT NULL,
    granted BOOLEAN NOT NULL,
    policy_version VARCHAR(32) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, purpose)
);

CREATE TABLE bolivia_ai.nubefin_distillation_outbox (
    trace_id VARCHAR(64) PRIMARY KEY,
    provenance VARCHAR(40) NOT NULL,
    sanitized_prompt VARCHAR(1024) NOT NULL,
    structured_target_json VARCHAR(2048) NOT NULL,
    exported_at TIMESTAMP WITH TIME ZONE
);

--rollback DROP SCHEMA IF EXISTS bolivia_ai CASCADE;
