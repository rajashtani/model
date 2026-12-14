package com.bank.issuerservices.authz.controller;

import com.bank.issuerservices.authz.model.AuthzEvaluateRequest;
import com.bank.issuerservices.authz.model.AuthzEvaluateResponse;
import com.bank.issuerservices.authz.service.AuthorizationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Runtime authorization evaluation endpoint consumed by Issuer Services domain backends.
 */
@RestController
@RequestMapping("/api/v1/authz")
public class AuthzController {

    private final AuthorizationService authorizationService;

    public AuthzController(AuthorizationService authorizationService) {
        this.authorizationService = authorizationService;
    }

    @PostMapping("/evaluate")
    public AuthzEvaluateResponse evaluate(@Valid @RequestBody AuthzEvaluateRequest request) {
        return authorizationService.evaluate(request);
    }
}
