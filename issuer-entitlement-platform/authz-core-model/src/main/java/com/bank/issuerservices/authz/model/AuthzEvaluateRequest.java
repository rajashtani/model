package com.bank.issuerservices.authz.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for {@code POST /api/v1/authz/evaluate}.
 */
public record AuthzEvaluateRequest(
        @NotBlank String userId,
        String platform,
        @NotBlank String capability,
        @NotBlank String action,
        @NotNull @Valid ResourceContext resource
) {
}
