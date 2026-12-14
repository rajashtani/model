package com.bank.issuerservices.authz.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * OPA REST Data API input wrapper matching {@code POST /v1/data/issuer/authz/allow}.
 */
public record OpaInputRequest(
        OpaInputPayload input
) {
    public record OpaInputPayload(
            @JsonProperty("context_db_enabled") boolean contextDbEnabled,
            SubjectContext subject,
            String capability,
            String action,
            ResourceContext resource,
            EemsEntitlementResponse eems,
            @JsonProperty("fine_grained_context") FineGrainedContextInput fineGrainedContext
    ) {
    }

    public record SubjectContext(String userId) {
    }

    public record FineGrainedContextInput(
            boolean found,
            boolean revoked,
            String expiresAt
    ) {
    }
}
