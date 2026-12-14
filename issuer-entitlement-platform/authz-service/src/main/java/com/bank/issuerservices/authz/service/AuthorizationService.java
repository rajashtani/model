package com.bank.issuerservices.authz.service;

import com.bank.issuerservices.authz.model.Action;
import com.bank.issuerservices.authz.model.AuthzEvaluateRequest;
import com.bank.issuerservices.authz.model.AuthzEvaluateResponse;
import com.bank.issuerservices.authz.model.Capability;
import com.bank.issuerservices.authz.model.EemsEntitlementResponse;
import com.bank.issuerservices.authz.model.EemsEntitlementResponse.EemsGrant;
import com.bank.issuerservices.authz.model.OpaInputRequest;
import com.bank.issuerservices.authz.model.OpaInputRequest.FineGrainedContextInput;
import com.bank.issuerservices.authz.model.OpaInputRequest.OpaInputPayload;
import com.bank.issuerservices.authz.model.OpaInputRequest.SubjectContext;
import com.bank.issuerservices.authz.model.ResourceContext;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * Orchestrates EEMS lookup, optional fine-grained context verification, and OPA evaluation.
 */
@Service
public class AuthorizationService {

    private static final Logger log = LoggerFactory.getLogger(AuthorizationService.class);

    private final EemsRestClient eemsRestClient;
    private final ContextLookupService contextLookupService;
    private final OpaClientService opaClientService;
    private final ObjectMapper objectMapper;

    public AuthorizationService(
            EemsRestClient eemsRestClient,
            ContextLookupService contextLookupService,
            OpaClientService opaClientService,
            ObjectMapper objectMapper
    ) {
        this.eemsRestClient = eemsRestClient;
        this.contextLookupService = contextLookupService;
        this.opaClientService = opaClientService;
        this.objectMapper = objectMapper;
    }

    public AuthzEvaluateResponse evaluate(AuthzEvaluateRequest request) {
        EemsEntitlementResponse eems = eemsRestClient.fetchEntitlements(request.userId());
        FineGrainedContextInput fineGrainedContext = contextLookupService.lookupContext(
                request.userId(),
                eems.orgId(),
                request.resource()
        );

        OpaInputRequest opaInput = new OpaInputRequest(new OpaInputPayload(
                contextLookupService.isContextDbEnabled(),
                new SubjectContext(request.userId()),
                request.capability(),
                request.action(),
                request.resource(),
                eems,
                fineGrainedContext
        ));

        boolean allowed = opaClientService.evaluate(opaInput);
        String reason = resolveReason(allowed, eems, fineGrainedContext);
        logStructuredDecision(request, allowed, reason);
        return new AuthzEvaluateResponse(allowed, reason);
    }

    public void assertCapability(String userId, Capability capability, Action action) {
        EemsEntitlementResponse eems = eemsRestClient.fetchEntitlements(userId);
        ResourceContext adminResource = eems.grants().stream()
                .filter(g -> g.capabilities().contains(capability.name()))
                .findFirst()
                .map(this::deriveAdminResourceContext)
                .orElse(new ResourceContext("NAM", "BOND_CORP_HIGH_GRADE", "GLOBAL", "*", ""));

        AuthzEvaluateResponse decision = evaluate(new AuthzEvaluateRequest(
                userId,
                capability.getPlatform().name(),
                capability.name(),
                action.name(),
                adminResource
        ));
        if (!decision.allowed()) {
            throw new AccessDeniedException("User " + userId + " lacks " + capability.name() + ":" + action.name());
        }
    }

    private ResourceContext deriveAdminResourceContext(EemsGrant grant) {
        String region = grant.regions().isEmpty() ? "NAM" : grant.regions().get(0);
        String product = grant.products().isEmpty() ? "BOND_CORP_HIGH_GRADE" : grant.products().get(0);
        String scopeType = "GLOBAL";
        String scopeId = "*";
        if (!grant.scopes().isEmpty()) {
            var firstScope = grant.scopes().get(0);
            scopeType = firstScope.scopeType();
            if (!firstScope.scopeIds().isEmpty()) {
                scopeId = firstScope.scopeIds().get(0);
            }
        }
        return new ResourceContext(region, product, scopeType, scopeId, "");
    }

    private String resolveReason(
            boolean allowed,
            EemsEntitlementResponse eems,
            FineGrainedContextInput fineGrainedContext
    ) {
        if (allowed) {
            return "OPA_ALLOW";
        }
        if (eems.grants() == null || eems.grants().isEmpty()) {
            return "EEMS_NO_GRANTS";
        }
        if (contextLookupService.isContextDbEnabled() && fineGrainedContext.revoked()) {
            return "CONTEXT_REVOKED";
        }
        return "OPA_POLICY_DENY";
    }

    private void logStructuredDecision(AuthzEvaluateRequest request, boolean allowed, String reason) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("event", "AUTHZ_DECISION");
        event.put("userId", request.userId());
        event.put("platform", request.platform());
        event.put("capability", request.capability());
        event.put("action", request.action());
        event.put("region", request.resource().region());
        event.put("productCode", request.resource().productCode());
        event.put("scopeType", request.resource().scopeType());
        event.put("scopeId", request.resource().scopeId());
        event.put("allowed", allowed);
        event.put("reason", reason);
        try {
            log.info(objectMapper.writeValueAsString(event));
        } catch (JacksonException ex) {
            log.info("AUTHZ_DECISION userId={} capability={} action={} allowed={} reason={}",
                    request.userId(), request.capability(), request.action(), allowed, reason);
        }
    }
}
