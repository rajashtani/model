package issuer.authz

import rego.v1

default allow := false

allow if {
    some grant in matching_grants
    fine_grained_context_valid(grant)
    sod_control_valid
}

# Gate 1: Live EEMS JSON Grant Evaluation (No status field, no grantId)
matching_grants contains grant if {
    eems := input.eems
    count(eems.grants) > 0
    not is_expired(object.get(eems, "expiresAt", null))

    some grant in eems.grants
    input.resource.region in grant.regions
    input.resource.productCode in grant.products
    input.capability in grant.capabilities
    input.action in grant.actions
    scope_matches(grant.scopes, input.resource)
}

scope_matches(scopes, resource) if {
    some s in scopes
    s.scopeType == "GLOBAL"
    not is_expired(object.get(s, "validUntil", null))
}

scope_matches(scopes, resource) if {
    some s in scopes
    s.scopeType == resource.scopeType
    resource.scopeId in s.scopeIds
    not is_expired(object.get(s, "validUntil", null))
}

is_expired(ts) if {
    ts != null
    ts != ""
    time.now_ns() >= time.parse_rfc3339_ns(ts)
}

# Gate 2: Optional Fine-Grained Context DB Check (6-Month TTL & Deal / PIM / EPIM Scoping)
fine_grained_context_valid(grant) if {
    not input.context_db_enabled
}

fine_grained_context_valid(grant) if {
    input.context_db_enabled
    constraints := object.get(grant, "constraints", {})
    not object.get(constraints, "requireContextDbVerification", false)
}

fine_grained_context_valid(grant) if {
    input.context_db_enabled
    constraints := object.get(grant, "constraints", {})
    object.get(constraints, "requireContextDbVerification", false)
    ctx := input.fine_grained_context
    ctx.found == true
    ctx.revoked == false
    not is_expired(object.get(ctx, "expiresAt", null))
}

# Gate 3: Maker-Checker Segregation of Duties (SoD via Domain-Supplied makerId)
sod_control_valid if {
    not requires_sod_check
}

sod_control_valid if {
    requires_sod_check
    attrs := object.get(input.eems, "globalAttributes", {})
    object.get(attrs, "soDExempt", false) == true
}

sod_control_valid if {
    requires_sod_check
    input.resource.makerId != ""
    input.subject.userId != input.resource.makerId
}

requires_sod_check if {
    input.action == "APPROVE"
    input.capability in {"SSI_MAINTENANCE", "PAYMENT_INITIATION", "KYC_SCREENING"}
}
