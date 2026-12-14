package com.bank.issuerservices.authz.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed configuration properties for EEMS, OPA, optional context DB, and local dev bypass.
 */
@ConfigurationProperties(prefix = "entitlement")
public record EntitlementProperties(
        EemsProperties eems,
        OpaProperties opa,
        ContextDbProperties contextDb,
        LocalProperties local
) {
    public EntitlementProperties {
        eems = eems == null ? new EemsProperties("http://localhost:8089", 60, 2000) : eems;
        opa = opa == null ? new OpaProperties("http://localhost:8181", "/v1/data/issuer/authz/allow", 1000) : opa;
        contextDb = contextDb == null ? new ContextDbProperties(true) : contextDb;
        local = local == null ? new LocalProperties("usr_ops_admin", List.of("http://localhost:5173")) : local;
    }

    public record EemsProperties(String baseUrl, int cacheTtlSeconds, int timeoutMs) {
        public EemsProperties {
            if (cacheTtlSeconds <= 0) {
                cacheTtlSeconds = 60;
            }
            if (timeoutMs <= 0) {
                timeoutMs = 2000;
            }
        }
    }

    public record OpaProperties(String baseUrl, String policyPath, int timeoutMs) {
        public OpaProperties {
            if (policyPath == null || policyPath.isBlank()) {
                policyPath = "/v1/data/issuer/authz/allow";
            }
            if (timeoutMs <= 0) {
                timeoutMs = 1000;
            }
        }
    }

    public record ContextDbProperties(boolean enabled) {
    }

    public record LocalProperties(String defaultMockUser, List<String> corsAllowedOrigins) {
        public LocalProperties {
            if (defaultMockUser == null || defaultMockUser.isBlank()) {
                defaultMockUser = "usr_ops_admin";
            }
            corsAllowedOrigins = corsAllowedOrigins == null ? List.of("http://localhost:5173") : corsAllowedOrigins;
        }
    }
}
