package com.bank.issuerservices.authz.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

/**
 * Frontend bootstrap contract returned by {@code GET /api/v1/me/entitlements}.
 */
public record UiEntitlementResponse(
        String userId,
        String orgId,
        String orgName,
        String principalType,
        List<String> platforms,
        String defaultPlatform,
        List<String> capabilities,
        Map<String, List<String>> actionsByCapability,
        List<String> products,
        List<String> regions,
        List<String> dealScopes,
        ProgramScopes programScopes
) {
    public record ProgramScopes(
            @JsonProperty("PIM") List<String> pim,
            @JsonProperty("EPIM") List<String> epim
    ) {
        public ProgramScopes {
            pim = pim == null ? List.of() : List.copyOf(pim);
            epim = epim == null ? List.of() : List.copyOf(epim);
        }
    }
}
