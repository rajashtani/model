package issuer.authz_test

import data.issuer.authz
import rego.v1

test_internal_ops_allow_in_authorized_region if {
    authz.allow with input as {
        "context_db_enabled": true,
        "subject": {"userId": "usr_asset_ops_nam"},
        "capability": "ASSET_SERVICING_LIFECYCLE",
        "action": "READ",
        "resource": {
            "region": "NAM",
            "productCode": "BOND_CORP_HIGH_GRADE",
            "scopeType": "GLOBAL",
            "scopeId": "*",
            "makerId": "",
        },
        "eems": {
            "userId": "usr_asset_ops_nam",
            "expiresAt": "2099-12-31T23:59:59Z",
            "grants": [{
                "capabilities": ["ASSET_SERVICING_LIFECYCLE", "SSI_MAINTENANCE"],
                "actions": ["READ", "APPROVE"],
                "products": ["BOND_CORP_HIGH_GRADE"],
                "regions": ["NAM"],
                "scopes": [{"scopeType": "GLOBAL", "scopeIds": ["*"], "validUntil": "2099-12-31T23:59:59Z"}],
                "constraints": {"requireContextDbVerification": false},
            }],
            "globalAttributes": {"soDExempt": false},
        },
        "fine_grained_context": {"found": false, "revoked": false, "expiresAt": null},
    }
}

test_internal_ops_deny_cross_region if {
    not authz.allow with input as {
        "context_db_enabled": true,
        "subject": {"userId": "usr_asset_ops_nam"},
        "capability": "ASSET_SERVICING_LIFECYCLE",
        "action": "READ",
        "resource": {
            "region": "EMEA",
            "productCode": "BOND_CORP_HIGH_GRADE",
            "scopeType": "GLOBAL",
            "scopeId": "*",
            "makerId": "",
        },
        "eems": {
            "userId": "usr_asset_ops_nam",
            "expiresAt": "2099-12-31T23:59:59Z",
            "grants": [{
                "capabilities": ["ASSET_SERVICING_LIFECYCLE"],
                "actions": ["READ"],
                "products": ["BOND_CORP_HIGH_GRADE"],
                "regions": ["NAM"],
                "scopes": [{"scopeType": "GLOBAL", "scopeIds": ["*"], "validUntil": "2099-12-31T23:59:59Z"}],
                "constraints": {"requireContextDbVerification": false},
            }],
            "globalAttributes": {"soDExempt": false},
        },
        "fine_grained_context": {"found": false, "revoked": false, "expiresAt": null},
    }
}

test_nonexistent_user_empty_grants_deny if {
    not authz.allow with input as {
        "context_db_enabled": true,
        "subject": {"userId": "usr_nonexistent"},
        "capability": "DEAL_NEGOTIATION_PORTAL",
        "action": "READ",
        "resource": {
            "region": "NAM",
            "productCode": "DELAYED_DRAW_TL",
            "scopeType": "DEAL",
            "scopeId": "DEAL_10045",
            "makerId": "",
        },
        "eems": {"userId": "usr_nonexistent", "grants": []},
        "fine_grained_context": {"found": false, "revoked": false, "expiresAt": null},
    }
}

test_external_counsel_allow_within_ttl if {
    authz.allow with input as {
        "context_db_enabled": true,
        "subject": {"userId": "usr_ext_78421"},
        "capability": "DEAL_NEGOTIATION_PORTAL",
        "action": "READ",
        "resource": {
            "region": "NAM",
            "productCode": "DELAYED_DRAW_TL",
            "scopeType": "DEAL",
            "scopeId": "DEAL_10045",
            "makerId": "",
        },
        "eems": {
            "userId": "usr_ext_78421",
            "expiresAt": "2099-06-12T19:27:00Z",
            "grants": [{
                "capabilities": ["DEAL_NEGOTIATION_PORTAL", "DEAL_DOCUMENTS"],
                "actions": ["READ", "CREATE", "UPDATE"],
                "products": ["DELAYED_DRAW_TL", "ESCROW_MA"],
                "regions": ["NAM", "EMEA"],
                "scopes": [{"scopeType": "DEAL", "scopeIds": ["DEAL_10045", "DEAL_10089"], "validUntil": "2099-06-12T19:27:00Z"}],
                "constraints": {"requireContextDbVerification": true},
            }],
            "globalAttributes": {"soDExempt": false},
        },
        "fine_grained_context": {
            "found": true,
            "revoked": false,
            "expiresAt": "2099-06-12T19:27:00Z",
        },
    }
}

test_external_counsel_deny_when_expired if {
    not authz.allow with input as {
        "context_db_enabled": true,
        "subject": {"userId": "usr_ext_78421"},
        "capability": "DEAL_NEGOTIATION_PORTAL",
        "action": "READ",
        "resource": {
            "region": "NAM",
            "productCode": "DELAYED_DRAW_TL",
            "scopeType": "DEAL",
            "scopeId": "DEAL_10045",
            "makerId": "",
        },
        "eems": {
            "userId": "usr_ext_78421",
            "expiresAt": "2099-06-12T19:27:00Z",
            "grants": [{
                "capabilities": ["DEAL_NEGOTIATION_PORTAL"],
                "actions": ["READ"],
                "products": ["DELAYED_DRAW_TL"],
                "regions": ["NAM"],
                "scopes": [{"scopeType": "DEAL", "scopeIds": ["DEAL_10045"], "validUntil": "2099-06-12T19:27:00Z"}],
                "constraints": {"requireContextDbVerification": true},
            }],
            "globalAttributes": {"soDExempt": false},
        },
        "fine_grained_context": {
            "found": true,
            "revoked": false,
            "expiresAt": "2020-01-01T00:00:00Z",
        },
    }
}

test_ipa_program_allow_and_unmapped_deny if {
    base_eems := {
        "userId": "usr_ipa_client_01",
        "expiresAt": "2099-06-13T12:00:00Z",
        "grants": [{
            "capabilities": ["IPA_PORTAL", "IPA_TRANSACTION_REPORTS"],
            "actions": ["READ", "EXPORT"],
            "products": ["IPA_PIM", "IPA_EPIM"],
            "regions": ["NAM", "EMEA"],
            "scopes": [{"scopeType": "PROGRAM", "scopeIds": ["PIM_2026_01", "EPIM_2026_02"], "validUntil": "2099-06-13T12:00:00Z"}],
            "constraints": {"requireContextDbVerification": true},
        }],
        "globalAttributes": {"soDExempt": false},
    }

    authz.allow with input as {
        "context_db_enabled": true,
        "subject": {"userId": "usr_ipa_client_01"},
        "capability": "IPA_PORTAL",
        "action": "READ",
        "resource": {
            "region": "NAM",
            "productCode": "IPA_PIM",
            "scopeType": "PROGRAM",
            "scopeId": "PIM_2026_01",
            "makerId": "",
        },
        "eems": base_eems,
        "fine_grained_context": {"found": true, "revoked": false, "expiresAt": "2099-06-13T12:00:00Z"},
    }

    not authz.allow with input as {
        "context_db_enabled": true,
        "subject": {"userId": "usr_ipa_client_01"},
        "capability": "IPA_PORTAL",
        "action": "READ",
        "resource": {
            "region": "NAM",
            "productCode": "IPA_EPIM",
            "scopeType": "PROGRAM",
            "scopeId": "EPIM_UNMAPPED_99",
            "makerId": "",
        },
        "eems": base_eems,
        "fine_grained_context": {"found": false, "revoked": false, "expiresAt": null},
    }
}

test_maker_checker_sod_deny_self_approval_allow_different_checker if {
    eems := {
        "userId": "usr_asset_ops_nam",
        "expiresAt": "2099-12-31T23:59:59Z",
        "grants": [{
            "capabilities": ["SSI_MAINTENANCE", "PAYMENT_INITIATION"],
            "actions": ["READ", "APPROVE"],
            "products": ["BOND_CORP_HIGH_GRADE"],
            "regions": ["NAM"],
            "scopes": [{"scopeType": "GLOBAL", "scopeIds": ["*"], "validUntil": "2099-12-31T23:59:59Z"}],
            "constraints": {"requireContextDbVerification": false},
        }],
        "globalAttributes": {"soDExempt": false},
    }

    not authz.allow with input as {
        "context_db_enabled": true,
        "subject": {"userId": "usr_asset_ops_nam"},
        "capability": "SSI_MAINTENANCE",
        "action": "APPROVE",
        "resource": {
            "region": "NAM",
            "productCode": "BOND_CORP_HIGH_GRADE",
            "scopeType": "GLOBAL",
            "scopeId": "*",
            "makerId": "usr_asset_ops_nam",
        },
        "eems": eems,
        "fine_grained_context": {"found": false, "revoked": false, "expiresAt": null},
    }

    authz.allow with input as {
        "context_db_enabled": true,
        "subject": {"userId": "usr_asset_ops_nam"},
        "capability": "PAYMENT_INITIATION",
        "action": "APPROVE",
        "resource": {
            "region": "NAM",
            "productCode": "BOND_CORP_HIGH_GRADE",
            "scopeType": "GLOBAL",
            "scopeId": "*",
            "makerId": "usr_other_maker",
        },
        "eems": eems,
        "fine_grained_context": {"found": false, "revoked": false, "expiresAt": null},
    }
}
