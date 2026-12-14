package com.bank.issuerservices.authz.controller;

import com.bank.issuerservices.authz.config.UserPrincipalResolver;
import com.bank.issuerservices.authz.model.Action;
import com.bank.issuerservices.authz.model.Capability;
import com.bank.issuerservices.authz.model.CreateDealParticipantRequest;
import com.bank.issuerservices.authz.model.CreateIpaProgramMappingRequest;
import com.bank.issuerservices.authz.model.DealParticipantDto;
import com.bank.issuerservices.authz.model.IpaProgramMappingDto;
import com.bank.issuerservices.authz.service.AuthorizationService;
import com.bank.issuerservices.authz.service.ContextLookupService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fine-grained Deal &amp; IPA PIM/EPIM Context Admin APIs guarded by {@code CONTEXT_ADMIN}.
 */
@RestController
@RequestMapping("/api/v1/context")
public class ContextAdminController {

    private final UserPrincipalResolver principalResolver;
    private final AuthorizationService authorizationService;
    private final ContextLookupService contextLookupService;

    public ContextAdminController(
            UserPrincipalResolver principalResolver,
            AuthorizationService authorizationService,
            ContextLookupService contextLookupService
    ) {
        this.principalResolver = principalResolver;
        this.authorizationService = authorizationService;
        this.contextLookupService = contextLookupService;
    }

    @GetMapping("/deals")
    public List<DealParticipantDto> searchDeals(
            @RequestParam(required = false) String dealId,
            @RequestParam(required = false) String productCode,
            @RequestParam(required = false) String orgId
    ) {
        authorizationService.assertCapability(principalResolver.currentUserId(), Capability.CONTEXT_ADMIN, Action.READ);
        return contextLookupService.searchDeals(dealId, productCode, orgId);
    }

    @GetMapping("/deals/{dealId}/participants")
    public List<DealParticipantDto> listDealParticipants(@PathVariable String dealId) {
        authorizationService.assertCapability(principalResolver.currentUserId(), Capability.CONTEXT_ADMIN, Action.READ);
        return contextLookupService.listDealParticipants(dealId);
    }

    @PostMapping("/deals/{dealId}/participants")
    @ResponseStatus(HttpStatus.CREATED)
    public DealParticipantDto assignDealParticipant(
            @PathVariable String dealId,
            @Valid @RequestBody CreateDealParticipantRequest request
    ) {
        String actor = principalResolver.currentUserId();
        authorizationService.assertCapability(actor, Capability.CONTEXT_ADMIN, Action.CREATE);
        return contextLookupService.assignDealParticipant(dealId, request, actor);
    }

    @DeleteMapping("/deals/{dealId}/participants/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeDealParticipant(@PathVariable String dealId, @PathVariable UUID id) {
        authorizationService.assertCapability(principalResolver.currentUserId(), Capability.CONTEXT_ADMIN, Action.DELETE);
        contextLookupService.revokeDealParticipant(dealId, id);
    }

    @GetMapping("/ipa-programs")
    public List<IpaProgramMappingDto> listIpaPrograms(
            @RequestParam(required = false) String programType,
            @RequestParam(required = false) String region
    ) {
        authorizationService.assertCapability(principalResolver.currentUserId(), Capability.CONTEXT_ADMIN, Action.READ);
        return contextLookupService.listIpaPrograms(programType, region);
    }

    @PostMapping("/ipa-programs")
    @ResponseStatus(HttpStatus.CREATED)
    public IpaProgramMappingDto createIpaProgram(@Valid @RequestBody CreateIpaProgramMappingRequest request) {
        String actor = principalResolver.currentUserId();
        authorizationService.assertCapability(actor, Capability.CONTEXT_ADMIN, Action.CREATE);
        return contextLookupService.createIpaProgram(request, actor);
    }

    @DeleteMapping("/ipa-programs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeIpaProgram(@PathVariable UUID id) {
        authorizationService.assertCapability(principalResolver.currentUserId(), Capability.CONTEXT_ADMIN, Action.DELETE);
        contextLookupService.revokeIpaProgram(id);
    }
}
