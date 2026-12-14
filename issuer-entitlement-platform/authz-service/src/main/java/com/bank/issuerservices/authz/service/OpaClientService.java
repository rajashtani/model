package com.bank.issuerservices.authz.service;

import com.bank.issuerservices.authz.config.EntitlementProperties;
import com.bank.issuerservices.authz.model.OpaEvaluateResponse;
import com.bank.issuerservices.authz.model.OpaInputRequest;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Non-blocking REST client invoking Open Policy Agent {@code issuer.authz.allow}.
 */
@Service
public class OpaClientService {

    private final WebClient opaWebClient;
    private final EntitlementProperties properties;

    public OpaClientService(WebClient opaWebClient, EntitlementProperties properties) {
        this.opaWebClient = opaWebClient;
        this.properties = properties;
    }

    public boolean evaluate(OpaInputRequest request) {
        OpaEvaluateResponse response = opaWebClient.post()
                .uri(properties.opa().policyPath())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(OpaEvaluateResponse.class)
                .block();
        return response != null && response.isAllowed();
    }
}
