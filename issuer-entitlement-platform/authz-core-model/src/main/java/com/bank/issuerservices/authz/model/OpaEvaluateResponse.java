package com.bank.issuerservices.authz.model;

/**
 * OPA REST Data API response payload for boolean policy evaluation.
 */
public record OpaEvaluateResponse(
        Boolean result
) {
    public boolean isAllowed() {
        return Boolean.TRUE.equals(result);
    }
}
