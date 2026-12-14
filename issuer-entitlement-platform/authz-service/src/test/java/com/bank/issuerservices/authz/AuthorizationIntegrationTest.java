package com.bank.issuerservices.authz;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.bank.issuerservices.authz.domain.DealParticipantContextEntity;
import com.bank.issuerservices.authz.domain.IpaProgramMappingEntity;
import com.bank.issuerservices.authz.model.AuthzEvaluateRequest;
import com.bank.issuerservices.authz.model.AuthzEvaluateResponse;
import com.bank.issuerservices.authz.model.ResourceContext;
import com.bank.issuerservices.authz.model.UiEntitlementResponse;
import com.bank.issuerservices.authz.repository.DealParticipantContextRepository;
import com.bank.issuerservices.authz.repository.IpaProgramMappingRepository;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;


/**
 * Full end-to-end integration test with PostgreSQL 16 (Liquibase), real OPA container, and WireMock EEMS.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Testcontainers(disabledWithoutDocker = true)
class AuthorizationIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("entitlement_db")
            .withUsername("entitlement")
            .withPassword("entitlement");

    @Container
    static final GenericContainer<?> OPA = new GenericContainer<>("openpolicyagent/opa:latest")
            .withExposedPorts(8181)
            .withCopyFileToContainer(
                    MountableFile.forHostPath(Paths.get("../opa-policies/policies").toAbsolutePath()),
                    "/policies"
            )
            .withCommand("run", "--server", "--addr", ":8181", "/policies")
            .waitingFor(Wait.forHttp("/health").forStatusCode(200));

    static final WireMockServer EEMS_WIREMOCK = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    @BeforeAll
    static void startWireMock() {
        EEMS_WIREMOCK.start();
        stubPersonas();
    }

    @AfterAll
    static void stopWireMock() {
        EEMS_WIREMOCK.stop();
    }

    @DynamicPropertySource
    static void overrideProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("entitlement.opa.base-url", () -> "http://" + OPA.getHost() + ":" + OPA.getMappedPort(8181));
        registry.add("entitlement.eems.base-url", EEMS_WIREMOCK::baseUrl);
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private DealParticipantContextRepository dealRepository;

    @Autowired
    private IpaProgramMappingRepository ipaRepository;

    @BeforeEach
    void resetExpiredRow() {
        // Seed data in 002-seed-reference-data.sql already creates active DEAL_10045, expired DEAL_10089,
        // and active PIM_2026_01 / EPIM_2026_02.
        assertThat(dealRepository.count()).isGreaterThanOrEqualTo(2);
        assertThat(ipaRepository.count()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void scenario1_internalOpsAllowVsCrossRegionDeny() {
        var allowReq = new AuthzEvaluateRequest(
                "usr_asset_ops_nam",
                "ASSET_SERVICING",
                "ASSET_SERVICING_LIFECYCLE",
                "READ",
                new ResourceContext("NAM", "BOND_CORP_HIGH_GRADE", "GLOBAL", "*", "")
        );
        ResponseEntity<AuthzEvaluateResponse> allowRes = restTemplate.postForEntity(
                "/api/v1/authz/evaluate", allowReq, AuthzEvaluateResponse.class);
        assertThat(allowRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(allowRes.getBody()).isNotNull();
        assertThat(allowRes.getBody().allowed()).isTrue();

        var crossRegionReq = new AuthzEvaluateRequest(
                "usr_asset_ops_nam",
                "ASSET_SERVICING",
                "ASSET_SERVICING_LIFECYCLE",
                "READ",
                new ResourceContext("EMEA", "BOND_CORP_HIGH_GRADE", "GLOBAL", "*", "")
        );
        ResponseEntity<AuthzEvaluateResponse> denyRes = restTemplate.postForEntity(
                "/api/v1/authz/evaluate", crossRegionReq, AuthzEvaluateResponse.class);
        assertThat(denyRes.getBody()).isNotNull();
        assertThat(denyRes.getBody().allowed()).isFalse();
    }

    @Test
    void scenario2_nonExistentEemsUserReturnsDeny() {
        var req = new AuthzEvaluateRequest(
                "usr_nonexistent",
                "DEAL_SERVICING",
                "DEAL_NEGOTIATION_PORTAL",
                "READ",
                new ResourceContext("NAM", "DELAYED_DRAW_TL", "DEAL", "DEAL_10045", "")
        );
        ResponseEntity<AuthzEvaluateResponse> res = restTemplate.postForEntity(
                "/api/v1/authz/evaluate", req, AuthzEvaluateResponse.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().allowed()).isFalse();
    }

    @Test
    void scenario3_externalCounselAllowWithinTtlAndDenyAfterExpiration() {
        var activeReq = new AuthzEvaluateRequest(
                "usr_ext_78421",
                "DEAL_SERVICING",
                "DEAL_NEGOTIATION_PORTAL",
                "READ",
                new ResourceContext("NAM", "DELAYED_DRAW_TL", "DEAL", "DEAL_10045", "")
        );
        AuthzEvaluateResponse activeRes = restTemplate.postForObject(
                "/api/v1/authz/evaluate", activeReq, AuthzEvaluateResponse.class);
        assertThat(activeRes.allowed()).isTrue();

        var expiredReq = new AuthzEvaluateRequest(
                "usr_ext_78421",
                "DEAL_SERVICING",
                "DEAL_NEGOTIATION_PORTAL",
                "READ",
                new ResourceContext("NAM", "ESCROW_MA", "DEAL", "DEAL_10089", "")
        );
        AuthzEvaluateResponse expiredRes = restTemplate.postForObject(
                "/api/v1/authz/evaluate", expiredReq, AuthzEvaluateResponse.class);
        assertThat(expiredRes.allowed()).isFalse();
    }

    @Test
    void scenario4_ipaPimAndEpimProgramAllowVsUnmappedDenyAndUiBootstrap() {
        var pimAllow = new AuthzEvaluateRequest(
                "usr_ipa_client_01",
                "IPA_PORTAL",
                "IPA_PORTAL",
                "READ",
                new ResourceContext("NAM", "IPA_PIM", "PROGRAM", "PIM_2026_01", "")
        );
        assertThat(restTemplate.postForObject("/api/v1/authz/evaluate", pimAllow, AuthzEvaluateResponse.class).allowed())
                .isTrue();

        var unmappedDeny = new AuthzEvaluateRequest(
                "usr_ipa_client_01",
                "IPA_PORTAL",
                "IPA_PORTAL",
                "READ",
                new ResourceContext("NAM", "IPA_EPIM", "PROGRAM", "EPIM_UNMAPPED", "")
        );
        assertThat(restTemplate.postForObject("/api/v1/authz/evaluate", unmappedDeny, AuthzEvaluateResponse.class).allowed())
                .isFalse();

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Mock-User", "usr_ipa_client_01");
        ResponseEntity<UiEntitlementResponse> meRes = restTemplate.exchange(
                "/api/v1/me/entitlements",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                UiEntitlementResponse.class
        );
        assertThat(meRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(meRes.getBody()).isNotNull();
        assertThat(meRes.getBody().platforms()).containsExactly("IPA_PORTAL");
        assertThat(meRes.getBody().platforms()).doesNotContain("ASSET_SERVICING");
        assertThat(meRes.getBody().programScopes().pim()).containsExactly("PIM_2026_01");
        assertThat(meRes.getBody().programScopes().epim()).containsExactly("EPIM_2026_02");
    }

    @Test
    void scenario5_makerCheckerSodDenySelfApproval() {
        var selfApprove = new AuthzEvaluateRequest(
                "usr_asset_ops_nam",
                "ASSET_SERVICING",
                "SSI_MAINTENANCE",
                "APPROVE",
                new ResourceContext("NAM", "BOND_CORP_HIGH_GRADE", "GLOBAL", "*", "usr_asset_ops_nam")
        );
        assertThat(restTemplate.postForObject("/api/v1/authz/evaluate", selfApprove, AuthzEvaluateResponse.class).allowed())
                .isFalse();

        var checkerApprove = new AuthzEvaluateRequest(
                "usr_asset_ops_nam",
                "ASSET_SERVICING",
                "PAYMENT_INITIATION",
                "APPROVE",
                new ResourceContext("NAM", "BOND_CORP_HIGH_GRADE", "GLOBAL", "*", "usr_other_maker")
        );
        assertThat(restTemplate.postForObject("/api/v1/authz/evaluate", checkerApprove, AuthzEvaluateResponse.class).allowed())
                .isTrue();
    }

    private static void stubPersonas() {
        EEMS_WIREMOCK.stubFor(get(urlPathEqualTo("/api/v1/entitlements/usr_asset_ops_nam"))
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

        EEMS_WIREMOCK.stubFor(get(urlPathEqualTo("/api/v1/entitlements/usr_ext_78421"))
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

        EEMS_WIREMOCK.stubFor(get(urlPathEqualTo("/api/v1/entitlements/usr_ipa_client_01"))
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

        EEMS_WIREMOCK.stubFor(get(urlPathEqualTo("/api/v1/entitlements/usr_nonexistent"))
                .willReturn(aResponse().withStatus(404)));
    }
}
