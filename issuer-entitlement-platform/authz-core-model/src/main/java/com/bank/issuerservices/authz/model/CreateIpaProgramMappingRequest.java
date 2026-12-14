package com.bank.issuerservices.authz.model;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

/**
 * Request payload to map an IPA PIM or EPIM client/dealer program.
 */
public record CreateIpaProgramMappingRequest(
        @NotBlank String programId,
        @NotBlank String programType,
        @NotBlank String participantOrgId,
        String principalId,
        @NotBlank String region,
        Instant validUntil
) {
}
