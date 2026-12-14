package com.bank.issuerservices.authz.model;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

/**
 * Request payload to assign a deal participant with an optional explicit expiration (defaults to 6 months).
 */
public record CreateDealParticipantRequest(
        @NotBlank String productCode,
        @NotBlank String region,
        @NotBlank String principalId,
        @NotBlank String orgId,
        @NotBlank String dealRole,
        @NotBlank String dealLifecycle,
        Instant expiresAt
) {
}
