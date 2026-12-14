package com.bank.issuerservices.authz.model;

/**
 * Response payload for {@code POST /api/v1/authz/evaluate}.
 */
public record AuthzEvaluateResponse(
        boolean allowed,
        String reason
) {
}
