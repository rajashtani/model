package com.bank.issuerservices.authz.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Fine-grained deal participant assignment representation.
 */
public record DealParticipantDto(
        UUID id,
        String dealId,
        String productCode,
        String region,
        String principalId,
        String orgId,
        String dealRole,
        String dealLifecycle,
        Instant validFrom,
        Instant expiresAt,
        Instant revokedAt,
        String createdBy,
        Instant createdAt
) {
}
