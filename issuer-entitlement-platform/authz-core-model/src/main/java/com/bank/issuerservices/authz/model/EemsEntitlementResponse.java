package com.bank.issuerservices.authz.model;

import java.util.List;

/**
 * Authoritative EEMS REST response contract (cached in-memory only, never persisted locally).
 */
public record EemsEntitlementResponse(
        String schemaVersion,
        String userId,
        String principalType,
        String orgId,
        String orgName,
        String entitlementVersion,
        String evaluatedAt,
        String expiresAt,
        List<EemsGrant> grants,
        EemsGlobalAttributes globalAttributes
) {
    public EemsEntitlementResponse {
        grants = grants == null ? List.of() : List.copyOf(grants);
    }

    public record EemsGrant(
            List<String> roles,
            List<String> capabilities,
            List<String> actions,
            List<String> products,
            List<String> regions,
            List<EemsScope> scopes,
            EemsConstraints constraints
    ) {
        public EemsGrant {
            roles = roles == null ? List.of() : List.copyOf(roles);
            capabilities = capabilities == null ? List.of() : List.copyOf(capabilities);
            actions = actions == null ? List.of() : List.copyOf(actions);
            products = products == null ? List.of() : List.copyOf(products);
            regions = regions == null ? List.of() : List.copyOf(regions);
            scopes = scopes == null ? List.of() : List.copyOf(scopes);
        }
    }

    public record EemsScope(
            String scopeType,
            List<String> scopeIds,
            String validUntil
    ) {
        public EemsScope {
            scopeIds = scopeIds == null ? List.of() : List.copyOf(scopeIds);
        }
    }

    public record EemsConstraints(
            boolean requireContextDbVerification,
            String makerCheckerGroup
    ) {
    }

    public record EemsGlobalAttributes(
            boolean soDExempt,
            boolean mfaVerified
    ) {
    }
}
