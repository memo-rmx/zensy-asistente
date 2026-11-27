--liquibase formatted sql

--changeset zensy-bolivia:002-operational-web-auth-plans-legal
CREATE TABLE IF NOT EXISTS bolivia_ai.operational_user_account (
    user_id VARCHAR(64) PRIMARY KEY,
    display_name VARCHAR(120) NOT NULL,
    email_normalized VARCHAR(160) UNIQUE,
    phone_bo_e164 VARCHAR(24) UNIQUE,
    auth_method VARCHAR(32) NOT NULL,
    zensy_sub VARCHAR(128) UNIQUE,
    zensy_kyc_tier VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    passkey_credential_id VARCHAR(128) UNIQUE,
    passkey_public_spki VARCHAR(1024),
    referral_code VARCHAR(24) NOT NULL UNIQUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS bolivia_ai.operational_auth_session (
    session_id_hash VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    device_label VARCHAR(96) NOT NULL,
    auth_method VARCHAR(32) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_op_session_user FOREIGN KEY (user_id)
        REFERENCES bolivia_ai.operational_user_account(user_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_op_auth_session_user
    ON bolivia_ai.operational_auth_session(user_id);

CREATE TABLE IF NOT EXISTS bolivia_ai.user_subscription_and_quota (
    user_id VARCHAR(64) PRIMARY KEY,
    plan_code VARCHAR(32) NOT NULL DEFAULT 'FREE_BO',
    founder_slot_number INT UNIQUE,
    founder_locked_price_minor BIGINT,
    founder_locked_until_ym VARCHAR(16),
    zensy_linked_bonus_turns INT NOT NULL DEFAULT 0,
    prepaid_pack_turns INT NOT NULL DEFAULT 0,
    prepaid_expires_at TIMESTAMP WITH TIME ZONE,
    data_contribution_bonus_turns INT NOT NULL DEFAULT 0,
    referral_bonus_turns INT NOT NULL DEFAULT 0,
    turns_used_current_period INT NOT NULL DEFAULT 0,
    period_ym VARCHAR(16) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_founder_slot_bounds CHECK (
        founder_slot_number IS NULL OR (founder_slot_number >= 1 AND founder_slot_number <= 500)
    ),
    CONSTRAINT chk_non_negative_quotas CHECK (
        zensy_linked_bonus_turns >= 0
        AND prepaid_pack_turns >= 0
        AND data_contribution_bonus_turns >= 0
        AND referral_bonus_turns >= 0
        AND turns_used_current_period >= 0
    )
);

CREATE TABLE IF NOT EXISTS bolivia_ai.data_for_quota_contribution (
    contribution_id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    period_ym VARCHAR(16) NOT NULL,
    contribution_kind VARCHAR(32) NOT NULL,
    normalized_sha256 VARCHAR(64) NOT NULL UNIQUE,
    awarded_turns INT NOT NULL,
    sanitized_preview VARCHAR(512) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS bolivia_ai.legal_document_acceptance (
    user_id VARCHAR(64) NOT NULL,
    doc_code VARCHAR(40) NOT NULL,
    doc_version VARCHAR(32) NOT NULL,
    doc_sha256 VARCHAR(64) NOT NULL,
    accepted BOOLEAN NOT NULL,
    accepted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, doc_code)
);

ALTER TABLE bolivia_ai.nubefin_distillation_outbox
    ADD COLUMN IF NOT EXISTS owner_hmac VARCHAR(64);

--rollback DROP TABLE IF EXISTS bolivia_ai.legal_document_acceptance;
--rollback DROP TABLE IF EXISTS bolivia_ai.data_for_quota_contribution;
--rollback DROP TABLE IF EXISTS bolivia_ai.user_subscription_and_quota;
--rollback DROP TABLE IF EXISTS bolivia_ai.operational_auth_session;
--rollback DROP TABLE IF EXISTS bolivia_ai.operational_user_account;
