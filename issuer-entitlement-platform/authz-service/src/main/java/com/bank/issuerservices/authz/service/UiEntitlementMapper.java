package com.bank.issuerservices.authz.service;

import com.bank.issuerservices.authz.model.Capability;
import com.bank.issuerservices.authz.model.EemsEntitlementResponse;
import com.bank.issuerservices.authz.model.EemsEntitlementResponse.EemsGrant;
import com.bank.issuerservices.authz.model.EemsEntitlementResponse.EemsScope;
import com.bank.issuerservices.authz.model.PlatformCode;
import com.bank.issuerservices.authz.model.UiEntitlementResponse;
import com.bank.issuerservices.authz.model.UiEntitlementResponse.ProgramScopes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Maps live EEMS entitlements and optional fine-grained context scopes into the React bootstrap contract.
 */
@Service
public class UiEntitlementMapper {

    private final EemsRestClient eemsRestClient;
    private final ContextLookupService contextLookupService;

    public UiEntitlementMapper(EemsRestClient eemsRestClient, ContextLookupService contextLookupService) {
        this.eemsRestClient = eemsRestClient;
        this.contextLookupService = contextLookupService;
    }

    public UiEntitlementResponse buildBootstrapEntitlements(String userId) {
        EemsEntitlementResponse eems = eemsRestClient.fetchEntitlements(userId);
        if (eems.grants().isEmpty() || isExpired(eems.expiresAt())) {
            return new UiEntitlementResponse(
                    userId,
                    eems.orgId(),
                    eems.orgName(),
                    eems.principalType(),
                    List.of(),
                    null,
                    List.of(),
                    Map.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    new ProgramScopes(List.of(), List.of())
            );
        }

        Set<String> capabilities = new LinkedHashSet<>();
        Map<String, Set<String>> actionsByCap = new LinkedHashMap<>();
        Set<String> products = new LinkedHashSet<>();
        Set<String> regions = new LinkedHashSet<>();
        Set<String> eemsDealScopes = new LinkedHashSet<>();
        Set<String> eemsProgramScopes = new LinkedHashSet<>();
        boolean requiresDealDbCheck = false;
        boolean requiresProgramDbCheck = false;

        for (EemsGrant grant : eems.grants()) {
            List<EemsScope> activeScopes = grant.scopes().stream()
                    .filter(s -> !isExpired(s.validUntil()))
                    .toList();
            if (activeScopes.isEmpty()) {
                continue;
            }

            boolean verifyDb = contextLookupService.isContextDbEnabled()
                    && grant.constraints() != null
                    && grant.constraints().requireContextDbVerification();

            for (String cap : grant.capabilities()) {
                capabilities.add(cap);
                actionsByCap.computeIfAbsent(cap, ignored -> new LinkedHashSet<>()).addAll(grant.actions());
            }
            products.addAll(grant.products());
            regions.addAll(grant.regions());

            for (EemsScope scope : activeScopes) {
                if ("DEAL".equalsIgnoreCase(scope.scopeType())) {
                    eemsDealScopes.addAll(scope.scopeIds());
                    if (verifyDb) {
                        requiresDealDbCheck = true;
                    }
                } else if ("PROGRAM".equalsIgnoreCase(scope.scopeType())) {
                    eemsProgramScopes.addAll(scope.scopeIds());
                    if (verifyDb) {
                        requiresProgramDbCheck = true;
                    }
                }
            }
        }

        List<String> platforms = derivePlatforms(capabilities);
        String defaultPlatform = platforms.isEmpty() ? null : platforms.get(0);

        Map<String, List<String>> actionsMap = new LinkedHashMap<>();
        actionsByCap.forEach((cap, acts) -> actionsMap.put(cap, List.copyOf(acts)));

        List<String> finalDealScopes = resolveDealScopes(userId, eemsDealScopes, requiresDealDbCheck);
        ProgramScopes finalProgramScopes = resolveProgramScopes(
                userId, eems.orgId(), eemsProgramScopes, products, requiresProgramDbCheck);

        return new UiEntitlementResponse(
                eems.userId(),
                eems.orgId(),
                eems.orgName(),
                eems.principalType(),
                platforms,
                defaultPlatform,
                List.copyOf(capabilities),
                actionsMap,
                List.copyOf(products),
                List.copyOf(regions),
                finalDealScopes,
                finalProgramScopes
        );
    }

    private List<String> derivePlatforms(Set<String> capabilities) {
        Set<PlatformCode> discovered = new LinkedHashSet<>();
        for (String capName : capabilities) {
            try {
                discovered.add(Capability.valueOf(capName).getPlatform());
            } catch (IllegalArgumentException ignored) {
                // Ignore unrecognized capability strings from external catalog
            }
        }
        List<String> ordered = new ArrayList<>();
        for (PlatformCode code : PlatformCode.values()) {
            if (discovered.contains(code)) {
                ordered.add(code.name());
            }
        }
        return ordered;
    }

    private List<String> resolveDealScopes(String userId, Set<String> eemsDealScopes, boolean requiresDealDbCheck) {
        if (eemsDealScopes.isEmpty()) {
            return List.of();
        }
        if (!requiresDealDbCheck) {
            return List.copyOf(eemsDealScopes);
        }
        Set<String> activeDbDeals = contextLookupService.findActiveDealIds(userId);
        return eemsDealScopes.stream()
                .filter(activeDbDeals::contains)
                .toList();
    }

    private ProgramScopes resolveProgramScopes(
            String userId,
            String orgId,
            Set<String> eemsProgramScopes,
            Set<String> products,
            boolean requiresProgramDbCheck
    ) {
        if (eemsProgramScopes.isEmpty()) {
            return new ProgramScopes(List.of(), List.of());
        }
        if (requiresProgramDbCheck) {
            ProgramScopes dbScopes = contextLookupService.findActiveProgramIds(userId, orgId);
            List<String> pim = dbScopes.pim().stream().filter(eemsProgramScopes::contains).toList();
            List<String> epim = dbScopes.epim().stream().filter(eemsProgramScopes::contains).toList();
            return new ProgramScopes(pim, epim);
        }
        List<String> pim = new ArrayList<>();
        List<String> epim = new ArrayList<>();
        for (String scopeId : eemsProgramScopes) {
            if (scopeId.startsWith("EPIM") || (products.contains("IPA_EPIM") && !products.contains("IPA_PIM"))) {
                epim.add(scopeId);
            } else {
                pim.add(scopeId);
            }
        }
        return new ProgramScopes(pim, epim);
    }

    private static boolean isExpired(String ts) {
        if (ts == null || ts.isBlank()) {
            return false;
        }
        return !Instant.now().isBefore(Instant.parse(ts));
    }
}
