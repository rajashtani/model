package com.bank.issuerservices.authz.controller;

import com.bank.issuerservices.authz.config.UserPrincipalResolver;
import com.bank.issuerservices.authz.model.UiEntitlementResponse;
import com.bank.issuerservices.authz.service.UiEntitlementMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Bootstrap endpoint returning authorized portals, capabilities, products, and scopes for the UI.
 */
@RestController
@RequestMapping("/api/v1/me")
public class MeEntitlementsController {

    private final UserPrincipalResolver principalResolver;
    private final UiEntitlementMapper uiEntitlementMapper;

    public MeEntitlementsController(
            UserPrincipalResolver principalResolver,
            UiEntitlementMapper uiEntitlementMapper
    ) {
        this.principalResolver = principalResolver;
        this.uiEntitlementMapper = uiEntitlementMapper;
    }

    @GetMapping("/entitlements")
    public UiEntitlementResponse getMyEntitlements() {
        return uiEntitlementMapper.buildBootstrapEntitlements(principalResolver.currentUserId());
    }
}
