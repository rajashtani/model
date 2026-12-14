package com.bank.issuerservices.authz;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bank.issuerservices.authz.domain.DealParticipantContextEntity;
import com.bank.issuerservices.authz.domain.IpaProgramMappingEntity;
import com.bank.issuerservices.authz.repository.DealParticipantContextRepository;
import com.bank.issuerservices.authz.repository.IpaProgramMappingRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.extension.ResponseDefinitionTransformerV2;
import com.github.tomakehurst.wiremock.http.ResponseDefinition;
import com.github.tomakehurst.wiremock.stubbing.ServeEvent;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Docker-free Spring Boot verification suite exercising all 5 scenarios, OPA input wire contract,
 * Caffeine 60s caching, Context Admin CRUD, and 403 capability guards against H2 + WireMock.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class AuthorizationFlowVerificationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final WireMockServer WIREMOCK = new WireMockServer(
            WireMockConfiguration.options().dynamicPort().extensions(new OpaPolicyMirrorTransformer())
    );

    @BeforeAll
    static void startWireMock() {
        WIREMOCK.start();
        stubEemsAndOpa();
    }

    @AfterAll
    static void stopWireMock() {
        WIREMOCK.stop();
    }

    @DynamicPropertySource
    static void configureUrls(DynamicPropertyRegistry registry) {
        registry.add("entitlement.eems.base-url", WIREMOCK::baseUrl);
        registry.add("entitlement.opa.base-url", WIREMOCK::baseUrl);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DealParticipantContextRepository dealRepository;

    @Autowired
    private IpaProgramMappingRepository ipaRepository;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void setUpData() {
        dealRepository.deleteAll();
        ipaRepository.deleteAll();
        WIREMOCK.resetRequests();
        var cache = cacheManager.getCache("eemsEntitlements");
        if (cache != null) {
            cache.clear();
        }

        Instant now = Instant.now();

        DealParticipantContextEntity activeDeal = new DealParticipantContextEntity();
        activeDeal.setId(UUID.randomUUID());
        activeDeal.setDealId("DEAL_10045");
        activeDeal.setProductCode("DELAYED_DRAW_TL");
        activeDeal.setRegion("NAM");
        activeDeal.setPrincipalId("usr_ext_78421");
        activeDeal.setOrgId("ORG_LAW_402");
        activeDeal.setDealRole("EXT_DEAL_COUNSEL");
        activeDeal.setDealLifecycle("NEGOTIATION");
        activeDeal.setValidFrom(now.minus(5, ChronoUnit.DAYS));
        activeDeal.setExpiresAt(now.plus(175, ChronoUnit.DAYS));
        activeDeal.setCreatedBy("usr_ops_admin");
        activeDeal.setCreatedAt(now.minus(5, ChronoUnit.DAYS));
        dealRepository.save(activeDeal);

        DealParticipantContextEntity expiredDeal = new DealParticipantContextEntity();
        expiredDeal.setId(UUID.randomUUID());
        expiredDeal.setDealId("DEAL_10089");
        expiredDeal.setProductCode("ESCROW_MA");
        expiredDeal.setRegion("NAM");
        expiredDeal.setPrincipalId("usr_ext_78421");
        expiredDeal.setOrgId("ORG_LAW_402");
        expiredDeal.setDealRole("EXT_DEAL_COUNSEL");
        expiredDeal.setDealLifecycle("CLOSING");
        expiredDeal.setValidFrom(now.minus(190, ChronoUnit.DAYS));
        expiredDeal.setExpiresAt(now.minus(10, ChronoUnit.DAYS));
        expiredDeal.setCreatedBy("usr_ops_admin");
        expiredDeal.setCreatedAt(now.minus(190, ChronoUnit.DAYS));
        dealRepository.save(expiredDeal);

        IpaProgramMappingEntity pimMapping = new IpaProgramMappingEntity();
        pimMapping.setId(UUID.randomUUID());
        pimMapping.setProgramId("PIM_2026_01");
        pimMapping.setProgramType("PIM");
        pimMapping.setParticipantOrgId("ORG_DEALER_901");
        pimMapping.setPrincipalId("usr_ipa_client_01");
        pimMapping.setRegion("NAM");
        pimMapping.setValidUntil(now.plus(180, ChronoUnit.DAYS));
        pimMapping.setCreatedBy("usr_ops_admin");
        pimMapping.setCreatedAt(now);
        ipaRepository.save(pimMapping);

        IpaProgramMappingEntity epimOrgMapping = new IpaProgramMappingEntity();
        epimOrgMapping.setId(UUID.randomUUID());
        epimOrgMapping.setProgramId("EPIM_2026_02");
        epimOrgMapping.setProgramType("EPIM");
        epimOrgMapping.setParticipantOrgId("ORG_DEALER_901");
        epimOrgMapping.setPrincipalId(null);
        epimOrgMapping.setRegion("EMEA");
        epimOrgMapping.setValidUntil(now.plus(180, ChronoUnit.DAYS));
        epimOrgMapping.setCreatedBy("usr_ops_admin");
        epimOrgMapping.setCreatedAt(now);
        ipaRepository.save(epimOrgMapping);
    }

    @Test
    void scenario1_internalOpsAllowAndCrossRegionDenyAndCaching() throws Exception {
        String allowBody = """
                {
                  "userId": "usr_asset_ops_nam",
                  "platform": "ASSET_SERVICING",
                  "capability": "ASSET_SERVICING_LIFECYCLE",
                  "action": "READ",
                  "resource": {
                    "region": "NAM",
                    "productCode": "BOND_CORP_HIGH_GRADE",
                    "scopeType": "GLOBAL",
                    "scopeId": "*",
                    "makerId": ""
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(allowBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.reason").value("OPA_ALLOW"));

        String crossRegionBody = """
                {
                  "userId": "usr_asset_ops_nam",
                  "platform": "ASSET_SERVICING",
                  "capability": "ASSET_SERVICING_LIFECYCLE",
                  "action": "READ",
                  "resource": {
                    "region": "EMEA",
                    "productCode": "BOND_CORP_HIGH_GRADE",
                    "scopeType": "GLOBAL",
                    "scopeId": "*",
                    "makerId": ""
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crossRegionBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false));

        // Caffeine 60s cache should avoid calling EEMS a second time for the same userId
        WIREMOCK.verify(1, getRequestedFor(urlPathEqualTo("/api/v1/entitlements/usr_asset_ops_nam")));
    }

    @Test
    void scenario2_nonExistentEemsUser404ReturnsDeny() throws Exception {
        String body = """
                {
                  "userId": "usr_nonexistent",
                  "platform": "DEAL_SERVICING",
                  "capability": "DEAL_NEGOTIATION_PORTAL",
                  "action": "READ",
                  "resource": {
                    "region": "NAM",
                    "productCode": "DELAYED_DRAW_TL",
                    "scopeType": "DEAL",
                    "scopeId": "DEAL_10045",
                    "makerId": ""
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false))
                .andExpect(jsonPath("$.reason").value("EEMS_NO_GRANTS"));
    }

    @Test
    void scenario3_externalCounselWithinTtlAllowVsExpiredDeny() throws Exception {
        String activeBody = """
                {
                  "userId": "usr_ext_78421",
                  "platform": "DEAL_SERVICING",
                  "capability": "DEAL_NEGOTIATION_PORTAL",
                  "action": "READ",
                  "resource": {
                    "region": "NAM",
                    "productCode": "DELAYED_DRAW_TL",
                    "scopeType": "DEAL",
                    "scopeId": "DEAL_10045",
                    "makerId": ""
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activeBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true));

        String expiredBody = """
                {
                  "userId": "usr_ext_78421",
                  "platform": "DEAL_SERVICING",
                  "capability": "DEAL_NEGOTIATION_PORTAL",
                  "action": "READ",
                  "resource": {
                    "region": "NAM",
                    "productCode": "ESCROW_MA",
                    "scopeType": "DEAL",
                    "scopeId": "DEAL_10089",
                    "makerId": ""
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expiredBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false));
    }

    @Test
    void scenario4_ipaProgramAllowVsUnmappedDenyAndBootstrapContract() throws Exception {
        String pimAllow = """
                {
                  "userId": "usr_ipa_client_01",
                  "platform": "IPA_PORTAL",
                  "capability": "IPA_PORTAL",
                  "action": "READ",
                  "resource": {
                    "region": "NAM",
                    "productCode": "IPA_PIM",
                    "scopeType": "PROGRAM",
                    "scopeId": "PIM_2026_01",
                    "makerId": ""
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pimAllow))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true));

        String epimOrgAllow = """
                {
                  "userId": "usr_ipa_client_01",
                  "platform": "IPA_PORTAL",
                  "capability": "IPA_TRANSACTION_REPORTS",
                  "action": "EXPORT",
                  "resource": {
                    "region": "EMEA",
                    "productCode": "IPA_EPIM",
                    "scopeType": "PROGRAM",
                    "scopeId": "EPIM_2026_02",
                    "makerId": ""
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(epimOrgAllow))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true));

        String unmappedDeny = """
                {
                  "userId": "usr_ipa_client_01",
                  "platform": "IPA_PORTAL",
                  "capability": "IPA_PORTAL",
                  "action": "READ",
                  "resource": {
                    "region": "NAM",
                    "productCode": "IPA_EPIM",
                    "scopeType": "PROGRAM",
                    "scopeId": "EPIM_UNMAPPED",
                    "makerId": ""
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unmappedDeny))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false));

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/me/entitlements")
                        .header("X-Mock-User", "usr_ipa_client_01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platforms[0]").value("IPA_PORTAL"))
                .andExpect(jsonPath("$.platforms.length()").value(1))
                .andExpect(jsonPath("$.defaultPlatform").value("IPA_PORTAL"))
                .andExpect(jsonPath("$.programScopes.PIM[0]").value("PIM_2026_01"))
                .andExpect(jsonPath("$.programScopes.EPIM[0]").value("EPIM_2026_02"));
    }

    @Test
    void scenario5_makerCheckerSodDenySelfApproval() throws Exception {
        String selfApprove = """
                {
                  "userId": "usr_asset_ops_nam",
                  "platform": "ASSET_SERVICING",
                  "capability": "SSI_MAINTENANCE",
                  "action": "APPROVE",
                  "resource": {
                    "region": "NAM",
                    "productCode": "BOND_CORP_HIGH_GRADE",
                    "scopeType": "GLOBAL",
                    "scopeId": "*",
                    "makerId": "usr_asset_ops_nam"
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(selfApprove))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false));

        String peerApprove = """
                {
                  "userId": "usr_asset_ops_nam",
                  "platform": "ASSET_SERVICING",
                  "capability": "PAYMENT_INITIATION",
                  "action": "APPROVE",
                  "resource": {
                    "region": "NAM",
                    "productCode": "BOND_CORP_HIGH_GRADE",
                    "scopeType": "GLOBAL",
                    "scopeId": "*",
                    "makerId": "usr_other_maker"
                  }
                }
                """;
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/authz/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(peerApprove))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true));
    }

    @Test
    void contextAdminCrudAndForbiddenGuardForExternalUser() throws Exception {
        // External counsel lacks CONTEXT_ADMIN -> 403 Forbidden
        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/context/deals")
                        .header("X-Mock-User", "usr_ext_78421"))
                .andExpect(status().isForbidden());

        // Ops admin creates a new deal participant (defaults to +6 months TTL) and revokes it
        String createPayload = """
                {
                  "productCode": "SYNDICATED_LOAN",
                  "region": "EMEA",
                  "principalId": "usr_ext_99999",
                  "orgId": "ORG_LAW_500",
                  "dealRole": "EXT_BORROWER_COUNSEL",
                  "dealLifecycle": "ORIGINATION"
                }
                """;
        String createdJson = mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/context/deals/DEAL_20001/participants")
                        .header("X-Mock-User", "usr_ops_admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dealId").value("DEAL_20001"))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String createdId = MAPPER.readTree(createdJson).get("id").asText();
        mockMvc.perform(delete("/api/v1/context/deals/DEAL_20001/participants/" + createdId)
                        .header("X-Mock-User", "usr_ops_admin"))
                .andExpect(status().isNoContent());

        DealParticipantContextEntity revoked = dealRepository.findById(UUID.fromString(createdId)).orElseThrow();
        assertThat(revoked.getRevokedAt()).isNotNull();
    }

    private static void stubEemsAndOpa() {
        WIREMOCK.stubFor(post(urlEqualTo("/v1/data/issuer/authz/allow"))
                .willReturn(aResponse().withTransformers("opa-policy-mirror")));

        WIREMOCK.stubFor(get(urlPathEqualTo("/api/v1/entitlements/usr_ops_admin"))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody("""
                        {
                          "schemaVersion": "1.0",
                          "userId": "usr_ops_admin",
                          "principalType": "INTERNAL_OPS",
                          "orgId": "ORG_BANK_OPS",
                          "orgName": "Issuer Services Global Operations",
                          "expiresAt": "2028-12-31T23:59:59Z",
                          "grants": [{
                            "roles": ["ISSUER_OPS_ADMIN"],
                            "capabilities": ["DEAL_ORIGINATION", "DEAL_NEGOTIATION_PORTAL", "ASSET_SERVICING_LIFECYCLE", "IPA_PORTAL", "CONTEXT_ADMIN"],
                            "actions": ["READ", "CREATE", "UPDATE", "DELETE", "APPROVE", "EXPORT"],
                            "products": ["BOND_CORP_HIGH_GRADE", "DELAYED_DRAW_TL", "SYNDICATED_LOAN", "IPA_PIM", "IPA_EPIM"],
                            "regions": ["NAM", "EMEA"],
                            "scopes": [{"scopeType": "GLOBAL", "scopeIds": ["*"], "validUntil": "2028-12-31T23:59:59Z"}],
                            "constraints": {"requireContextDbVerification": false, "makerCheckerGroup": "OPS_CHECKER_NAM"}
                          }],
                          "globalAttributes": {"soDExempt": false, "mfaVerified": true}
                        }
                        """)));

        WIREMOCK.stubFor(get(urlPathEqualTo("/api/v1/entitlements/usr_asset_ops_nam"))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody("""
                        {
                          "schemaVersion": "1.0",
                          "userId": "usr_asset_ops_nam",
                          "principalType": "INTERNAL_OPS",
                          "orgId": "ORG_BANK_OPS",
                          "orgName": "Issuer Services NAM Operations",
                          "expiresAt": "2028-12-31T23:59:59Z",
                          "grants": [{
                            "roles": ["ASSET_SERVICING_CHECKER"],
                            "capabilities": ["ASSET_SERVICING_LIFECYCLE", "SSI_MAINTENANCE", "PAYMENT_INITIATION"],
                            "actions": ["READ", "CREATE", "UPDATE", "APPROVE"],
                            "products": ["BOND_CORP_HIGH_GRADE", "DELAYED_DRAW_TL"],
                            "regions": ["NAM"],
                            "scopes": [{"scopeType": "GLOBAL", "scopeIds": ["*"], "validUntil": "2028-12-31T23:59:59Z"}],
                            "constraints": {"requireContextDbVerification": false, "makerCheckerGroup": "ASSET_CHECKER_NAM"}
                          }],
                          "globalAttributes": {"soDExempt": false, "mfaVerified": true}
                        }
                        """)));

        WIREMOCK.stubFor(get(urlPathEqualTo("/api/v1/entitlements/usr_ext_78421"))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody("""
                        {
                          "schemaVersion": "1.0",
                          "userId": "usr_ext_78421",
                          "principalType": "EXTERNAL_COUNSEL",
                          "orgId": "ORG_LAW_402",
                          "orgName": "Sterling & Co LLP",
                          "expiresAt": "2028-06-12T19:27:00Z",
                          "grants": [{
                            "roles": ["EXT_DEAL_COUNSEL"],
                            "capabilities": ["DEAL_NEGOTIATION_PORTAL", "DEAL_DOCUMENTS"],
                            "actions": ["READ", "CREATE", "UPDATE"],
                            "products": ["DELAYED_DRAW_TL", "ESCROW_MA", "BOND_CORP_HIGH_GRADE"],
                            "regions": ["NAM", "EMEA"],
                            "scopes": [{"scopeType": "DEAL", "scopeIds": ["DEAL_10045", "DEAL_10089"], "validUntil": "2028-06-12T19:27:00Z"}],
                            "constraints": {"requireContextDbVerification": true, "makerCheckerGroup": null}
                          }],
                          "globalAttributes": {"soDExempt": false, "mfaVerified": true}
                        }
                        """)));

        WIREMOCK.stubFor(get(urlPathEqualTo("/api/v1/entitlements/usr_ipa_client_01"))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody("""
                        {
                          "schemaVersion": "1.0",
                          "userId": "usr_ipa_client_01",
                          "principalType": "EXTERNAL_IPA_CLIENT",
                          "orgId": "ORG_DEALER_901",
                          "orgName": "Apex Global Dealers Ltd",
                          "expiresAt": "2028-06-13T12:00:00Z",
                          "grants": [{
                            "roles": ["IPA_DEALER_VIEWER"],
                            "capabilities": ["IPA_PORTAL", "IPA_TRANSACTION_REPORTS", "IPA_ALLOCATIONS"],
                            "actions": ["READ", "EXPORT"],
                            "products": ["IPA_PIM", "IPA_EPIM"],
                            "regions": ["NAM", "EMEA"],
                            "scopes": [{"scopeType": "PROGRAM", "scopeIds": ["PIM_2026_01", "EPIM_2026_02"], "validUntil": "2028-06-13T12:00:00Z"}],
                            "constraints": {"requireContextDbVerification": true, "makerCheckerGroup": null}
                          }],
                          "globalAttributes": {"soDExempt": false, "mfaVerified": true}
                        }
                        """)));

        WIREMOCK.stubFor(get(urlPathEqualTo("/api/v1/entitlements/usr_nonexistent"))
                .willReturn(aResponse().withStatus(404)));
    }

    /**
     * WireMock transformer verifying the exact OPA input schema and evaluating Gates 1-3 identically to main.rego.
     */
    static final class OpaPolicyMirrorTransformer implements ResponseDefinitionTransformerV2 {

        private static final Set<String> SOD_CAPABILITIES = Set.of(
                "SSI_MAINTENANCE", "PAYMENT_INITIATION", "KYC_SCREENING"
        );

        @Override
        public ResponseDefinition transform(ServeEvent serveEvent) {
            try {
                JsonNode root = MAPPER.readTree(serveEvent.getRequest().getBodyAsString());
                JsonNode input = root.path("input");
                boolean allow = evaluatePolicy(input);
                return ResponseDefinitionBuilder.responseDefinition()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"result\":" + allow + "}")
                        .build();
            } catch (Exception ex) {
                return ResponseDefinitionBuilder.responseDefinition().withStatus(500).build();
            }
        }

        @Override
        public String getName() {
            return "opa-policy-mirror";
        }

        @Override
        public boolean applyGlobally() {
            return false;
        }

        private static boolean evaluatePolicy(JsonNode input) {
            JsonNode eems = input.path("eems");
            JsonNode grants = eems.path("grants");
            if (!grants.isArray() || grants.isEmpty() || isExpired(eems.path("expiresAt").asText(null))) {
                return false;
            }
            String region = input.path("resource").path("region").asText();
            String product = input.path("resource").path("productCode").asText();
            String capability = input.path("capability").asText();
            String action = input.path("action").asText();
            String scopeType = input.path("resource").path("scopeType").asText();
            String scopeId = input.path("resource").path("scopeId").asText();

            boolean contextDbEnabled = input.path("context_db_enabled").asBoolean();
            JsonNode ctx = input.path("fine_grained_context");

            boolean sodValid = checkSod(input);
            if (!sodValid) {
                return false;
            }

            for (JsonNode grant : grants) {
                if (!containsText(grant.path("regions"), region)
                        || !containsText(grant.path("products"), product)
                        || !containsText(grant.path("capabilities"), capability)
                        || !containsText(grant.path("actions"), action)
                        || !scopeMatches(grant.path("scopes"), scopeType, scopeId)) {
                    continue;
                }
                boolean requireDb = grant.path("constraints").path("requireContextDbVerification").asBoolean(false);
                if (!contextDbEnabled || !requireDb) {
                    return true;
                }
                if (ctx.path("found").asBoolean()
                        && !ctx.path("revoked").asBoolean()
                        && !isExpired(ctx.path("expiresAt").asText(null))) {
                    return true;
                }
            }
            return false;
        }

        private static boolean checkSod(JsonNode input) {
            String action = input.path("action").asText();
            String capability = input.path("capability").asText();
            if (!"APPROVE".equals(action) || !SOD_CAPABILITIES.contains(capability)) {
                return true;
            }
            if (input.path("eems").path("globalAttributes").path("soDExempt").asBoolean(false)) {
                return true;
            }
            String makerId = input.path("resource").path("makerId").asText("");
            String userId = input.path("subject").path("userId").asText("");
            return !makerId.isEmpty() && !userId.equals(makerId);
        }

        private static boolean scopeMatches(JsonNode scopes, String scopeType, String scopeId) {
            for (JsonNode s : scopes) {
                if (isExpired(s.path("validUntil").asText(null))) {
                    continue;
                }
                String st = s.path("scopeType").asText();
                if ("GLOBAL".equals(st)) {
                    return true;
                }
                if (st.equals(scopeType) && containsText(s.path("scopeIds"), scopeId)) {
                    return true;
                }
            }
            return false;
        }

        private static boolean containsText(JsonNode arr, String target) {
            for (JsonNode n : arr) {
                if (target.equals(n.asText())) {
                    return true;
                }
            }
            return false;
        }

        private static boolean isExpired(String ts) {
            if (ts == null || ts.isBlank() || "null".equals(ts)) {
                return false;
            }
            return !Instant.now().isBefore(Instant.parse(ts));
        }
    }
}
