package com.bank.issuerservices.authz.model;

/**
 * Resource target context passed to authorization evaluation and OPA.
 */
public record ResourceContext(
        String region,
        String productCode,
        String scopeType,
        String scopeId,
        String makerId
) {
    public ResourceContext {
        makerId = makerId == null ? "" : makerId;
    }
}
