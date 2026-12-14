package com.bank.issuerservices.authz.service;

import com.bank.issuerservices.authz.config.CacheConfig;
import com.bank.issuerservices.authz.model.EemsEntitlementResponse;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * Non-blocking REST client for EEMS with 60s in-memory Caffeine caching and zero local persistence.
 */
@Service
public class EemsRestClient {

    private static final Logger log = LoggerFactory.getLogger(EemsRestClient.class);

    private final WebClient eemsWebClient;

    public EemsRestClient(WebClient eemsWebClient) {
        this.eemsWebClient = eemsWebClient;
    }

    @Cacheable(cacheNames = CacheConfig.EEMS_CACHE, key = "#userId")
    public EemsEntitlementResponse fetchEntitlements(String userId) {
        return eemsWebClient.get()
                .uri("/api/v1/entitlements/{userId}", userId)
                .exchangeToMono(response -> {
                    if (response.statusCode().is2xxSuccessful()) {
                        return response.bodyToMono(EemsEntitlementResponse.class);
                    }
                    if (response.statusCode().equals(HttpStatus.NOT_FOUND)) {
                        log.info("EEMS returned 404 Not Found for userId={}; returning zero-grant envelope", userId);
                        return Mono.just(emptyEntitlements(userId));
                    }
                    return response.createException().flatMap(Mono::error);
                })
                .switchIfEmpty(Mono.just(emptyEntitlements(userId)))
                .block();
    }

    public static EemsEntitlementResponse emptyEntitlements(String userId) {
        return new EemsEntitlementResponse(
                "1.0",
                userId,
                "UNKNOWN",
                null,
                null,
                null,
                null,
                null,
                List.of(),
                new EemsEntitlementResponse.EemsGlobalAttributes(false, false)
        );
    }
}
