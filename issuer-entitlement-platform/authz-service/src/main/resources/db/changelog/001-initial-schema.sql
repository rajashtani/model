--liquibase formatted sql

--changeset entitlement-agent:001-create-context-tables
CREATE TABLE deal_participant_context (
    id                  UUID PRIMARY KEY,
    deal_id             VARCHAR(64)  NOT NULL,
    product_code        VARCHAR(64)  NOT NULL,
    region              VARCHAR(16)  NOT NULL,
    principal_id        VARCHAR(128) NOT NULL,
    org_id              VARCHAR(64)  NOT NULL,
    deal_role           VARCHAR(64)  NOT NULL,
    deal_lifecycle      VARCHAR(32)  NOT NULL,
    valid_from          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    expires_at          TIMESTAMPTZ,
    revoked_at          TIMESTAMPTZ,
    created_by          VARCHAR(128) NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_deal_principal_role UNIQUE (deal_id, principal_id, deal_role)
);

CREATE INDEX idx_deal_ctx_principal ON deal_participant_context(principal_id, deal_id) WHERE revoked_at IS NULL;
CREATE INDEX idx_deal_ctx_expiry ON deal_participant_context(expires_at) WHERE revoked_at IS NULL;

CREATE TABLE ipa_program_mapping (
    id                  UUID PRIMARY KEY,
    program_id          VARCHAR(64)  NOT NULL,
    program_type        VARCHAR(16)  NOT NULL,
    participant_org_id  VARCHAR(64)  NOT NULL,
    principal_id        VARCHAR(128),
    region              VARCHAR(16)  NOT NULL,
    valid_until         TIMESTAMPTZ,
    revoked_at          TIMESTAMPTZ,
    created_by          VARCHAR(128) NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_ipa_program_org_user UNIQUE NULLS NOT DISTINCT (program_id, program_type, participant_org_id, principal_id)
);

CREATE INDEX idx_ipa_program_lookup ON ipa_program_mapping(program_type, region, participant_org_id) WHERE revoked_at IS NULL;
