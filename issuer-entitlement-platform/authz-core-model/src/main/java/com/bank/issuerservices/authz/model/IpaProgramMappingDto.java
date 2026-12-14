package com.bank.issuerservices.authz.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Fine-grained IPA PIM/EPIM program mapping representation.
 */
public record IpaProgramMappingDto(
        UUID id,
        String programId,
        String programType,
        String participantOrgId,
        String principalId,
        String region,
        Instant validUntil,
        Instant revokedAt,
        String createdBy,
        Instant createdAt
) {
}
