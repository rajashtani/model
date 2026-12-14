--liquibase formatted sql

--changeset entitlement-agent:002-seed-reference-data
-- Active 6-month deal participant assignment for DEAL_10045 (External Counsel)
INSERT INTO deal_participant_context (
    id, deal_id, product_code, region, principal_id, org_id,
    deal_role, deal_lifecycle, valid_from, expires_at, revoked_at, created_by, created_at
) VALUES (
    '11111111-1111-1111-1111-111111111001',
    'DEAL_10045',
    'DELAYED_DRAW_TL',
    'NAM',
    'usr_ext_78421',
    'ORG_LAW_402',
    'EXT_DEAL_COUNSEL',
    'NEGOTIATION',
    NOW() - INTERVAL '5 days',
    NOW() + INTERVAL '175 days',
    NULL,
    'usr_ops_admin',
    NOW() - INTERVAL '5 days'
);

-- Expired deal participant assignment for DEAL_10089 (External Counsel TTL expired)
INSERT INTO deal_participant_context (
    id, deal_id, product_code, region, principal_id, org_id,
    deal_role, deal_lifecycle, valid_from, expires_at, revoked_at, created_by, created_at
) VALUES (
    '11111111-1111-1111-1111-111111111002',
    'DEAL_10089',
    'ESCROW_MA',
    'NAM',
    'usr_ext_78421',
    'ORG_LAW_402',
    'EXT_DEAL_COUNSEL',
    'CLOSING',
    NOW() - INTERVAL '190 days',
    NOW() - INTERVAL '10 days',
    NULL,
    'usr_ops_admin',
    NOW() - INTERVAL '190 days'
);

-- Active IPA PIM program mapping (user-scoped)
INSERT INTO ipa_program_mapping (
    id, program_id, program_type, participant_org_id, principal_id,
    region, valid_until, revoked_at, created_by, created_at
) VALUES (
    '22222222-2222-2222-2222-222222222001',
    'PIM_2026_01',
    'PIM',
    'ORG_DEALER_901',
    'usr_ipa_client_01',
    'NAM',
    NOW() + INTERVAL '365 days',
    NULL,
    'usr_ops_admin',
    NOW() - INTERVAL '10 days'
);

-- Active IPA EPIM program mapping (org-wide mapping)
INSERT INTO ipa_program_mapping (
    id, program_id, program_type, participant_org_id, principal_id,
    region, valid_until, revoked_at, created_by, created_at
) VALUES (
    '22222222-2222-2222-2222-222222222002',
    'EPIM_2026_02',
    'EPIM',
    'ORG_DEALER_901',
    NULL,
    'EMEA',
    NOW() + INTERVAL '365 days',
    NULL,
    'usr_ops_admin',
    NOW() - INTERVAL '10 days'
);

-- Expired IPA PIM program mapping
INSERT INTO ipa_program_mapping (
    id, program_id, program_type, participant_org_id, principal_id,
    region, valid_until, revoked_at, created_by, created_at
) VALUES (
    '22222222-2222-2222-2222-222222222003',
    'PIM_2025_OLD',
    'PIM',
    'ORG_DEALER_901',
    'usr_ipa_client_01',
    'NAM',
    NOW() - INTERVAL '15 days',
    NULL,
    'usr_ops_admin',
    NOW() - INTERVAL '200 days'
);
