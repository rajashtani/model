# Coding Agent Implementation Plan: Global Entitlement & Fine-Grained Context Service

## 1. Objective & Scope

Build a production-ready **Runtime Authorization & Fine-Grained Context Service** for **Issuer Services, Agency & Trust** (excluding ADR/DR) targeting **Java 21+** and **Spring Boot 4.2.0** inside an **already initialized empty Gradle project**, paired with a **React Module Federation Micro-Frontend (MFE)** (`entitlement-admin-mfe`) embeddable in host applications.

The system bridges:

1. **Enterprise Entitlement Management System (EEMS — Authoritative PAP):** Queried dynamically via REST (`userId` → JSON) with **no local database persistence of EEMS entitlements**. Offboarded users cease to exist in EEMS and cannot authenticate via Enterprise SSO/MFA.
2. **Open Policy Agent (OPA — PDP):** Evaluates sub-millisecond PBAC decisions combining the live/short-cached EEMS JSON response, request context, and optional fine-grained context data.
3. **Optional Fine-Grained Context Database (Oracle 23ai / 19c+) & React MFE:** Manages high-cardinality, time-bound, and program-level relationships (`DEAL_PARTICIPANT_CONTEXT` with 6-month TTL and `IPA_PROGRAM_MAPPING` for **IPA PIM & EPIM** across NAM/EMEA), exposes `GET /api/v1/me/entitlements` for host UI navigation/button gating, and provides an embeddable **Module Federation MFE** so host portals (**Deal Servicing**, **Asset Servicing**, **IPA Portal**) can mount fine-grained entitlement screens natively. Maker-Checker Segregation of Duties (SoD) is evaluated by OPA using `makerId` supplied directly by the calling domain services.

---

## 2. Existing Empty Gradle Project & Spring Boot 4.2.0 Setup

**Workspace & Framework Rules:**
* Operating inside an **already initialized empty Gradle project** — preserve `gradlew`, `gradle/wrapper/*`, and `rootProject.name`. Add `gradle/libs.versions.toml` and convert the root into a multi-module build (`authz-core-model` and `authz-service`).
* **Spring Boot 4.2.0 Modular Starters:** Use `spring-boot-starter-webmvc`, `spring-boot-starter-restclient` (imperative `RestClient` for EEMS & OPA), `spring-boot-starter-liquibase`, `spring-boot-starter-cache`, and dedicated `*-test` starters (`spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`, `spring-boot-starter-security-test`, `spring-boot-starter-restclient-test`, `spring-boot-starter-testcontainers`).
* **Jackson 3 & Spring Security 7.2:** Use `tools.jackson.*` for Jackson 3 mapper APIs (`com.fasterxml.jackson.annotation.*` for annotations) and explicitly configure stateless `SecurityFilterChain` with `.csrf(AbstractHttpConfigurer::disable)` plus CORS origins for host MFE portals.

### Target Directory Structure

```text
<existing-gradle-root>/
├── gradlew / gradlew.bat               # PRESERVE existing Gradle wrapper
├── gradle/
│   ├── wrapper/                        # PRESERVE existing wrapper properties/jar
│   └── libs.versions.toml              # Centralized Spring Boot 4.2.0 dependency catalog
├── settings.gradle.kts                 # Include authz-core-model, authz-service
├── build.gradle.kts                    # Shared Java 21 toolchain & BOM conventions
├── docker-compose.yml                  # Oracle Database Free (23ai) + OPA Server
├── opa-policies/                       # OPA Rego Policies & Unit Tests
│   ├── policies/main.rego
│   └── tests/main_test.rego
├── authz-core-model/                   # Subproject 1: DTOs, Product/Capability/Action Enums, EEMS & UI Contracts
│   ├── build.gradle.kts
│   └── src/main/java/com/bank/issuerservices/authz/model/
├── authz-service/                      # Subproject 2: Spring Boot 4.2.0 API + Liquibase (Oracle) + EEMS & OPA Clients
│   ├── build.gradle.kts
│   ├── src/main/java/com/bank/issuerservices/authz/
│   │   ├── config/                     # SecurityFilterChain (JWT + CORS), RestClients, Short-TTL Caffeine Cache
│   │   ├── controller/                 # /api/v1/authz/evaluate, /api/v1/me/entitlements, /api/v1/context/**
│   │   ├── domain/                     # JPA Entities (DealParticipantContext, IpaProgramMapping)
│   │   ├── repository/                 # Spring Data JPA Repositories
│   │   └── service/                    # EemsRestClient, OpaClientService, ContextLookupService, UiEntitlementMapper
│   └── src/main/resources/
│       ├── application.yml
│       └── db/changelog/
│           ├── db.changelog-master.yaml
│           └── 001-initial-schema.sql
└── entitlement-admin-mfe/              # React 19 + TypeScript + Vite Module Federation Remote MFE
    ├── package.json
    ├── vite.config.ts                  # @originjs/vite-plugin-federation exposing ./EntitlementAdminApp & ./EntitlementGuards
    └── src/
        ├── mfe/
        │   └── ExposedEntitlementAdmin.tsx  # Host-embeddable MFE wrapper (props-driven, no BrowserRouter, CSS-isolated)
        ├── authz/
        │   └── EntitlementContext.tsx       # Shared EntitlementProvider, useEntitlements(), ProtectedRoute, <Can/>
        ├── api/
        │   └── contextApi.ts                # Typed client accepting host apiBaseUrl + getAccessToken
        └── components/
            ├── DealParticipantManager.tsx   # Assign/Revoke External Counsel & Clients (6-mo TTL)
            └── IpaProgramMapper.tsx         # Map Clients & Dealers to IPA PIM & EPIM Programs
```

### Gradle Version Catalog & Build Files

#### 1. `gradle/libs.versions.toml`
```toml
[versions]
springBoot = "4.2.0"
springDependencyManagement = "1.1.7"
springdoc = "3.0.0"
wiremock = "3.12.0"

[libraries]
spring-boot-starter-webmvc = { module = "org.springframework.boot:spring-boot-starter-webmvc" }
spring-boot-starter-restclient = { module = "org.springframework.boot:spring-boot-starter-restclient" }
spring-boot-starter-data-jpa = { module = "org.springframework.boot:spring-boot-starter-data-jpa" }
spring-boot-starter-security = { module = "org.springframework.boot:spring-boot-starter-security" }
spring-boot-starter-oauth2-resource-server = { module = "org.springframework.boot:spring-boot-starter-oauth2-resource-server" }
spring-boot-starter-validation = { module = "org.springframework.boot:spring-boot-starter-validation" }
spring-boot-starter-cache = { module = "org.springframework.boot:spring-boot-starter-cache" }
spring-boot-starter-liquibase = { module = "org.springframework.boot:spring-boot-starter-liquibase" }
spring-boot-starter-actuator = { module = "org.springframework.boot:spring-boot-starter-actuator" }

caffeine = { module = "com.github.ben-manes.caffeine:caffeine" }
oracle-ojdbc11 = { module = "com.oracle.database.jdbc:ojdbc11" }
oracle-orai18n = { module = "com.oracle.database.nls:orai18n" }

jackson-annotations = { module = "com.fasterxml.jackson.core:jackson-annotations" }
jakarta-validation-api = { module = "jakarta.validation:jakarta.validation-api" }
springdoc-openapi-webmvc-ui = { module = "org.springdoc:springdoc-openapi-starter-webmvc-ui", version.ref = "springdoc" }

spring-boot-starter-webmvc-test = { module = "org.springframework.boot:spring-boot-starter-webmvc-test" }
spring-boot-starter-data-jpa-test = { module = "org.springframework.boot:spring-boot-starter-data-jpa-test" }
spring-boot-starter-security-test = { module = "org.springframework.boot:spring-boot-starter-security-test" }
spring-boot-starter-restclient-test = { module = "org.springframework.boot:spring-boot-starter-restclient-test" }
spring-boot-starter-testcontainers = { module = "org.springframework.boot:spring-boot-starter-testcontainers" }
testcontainers-junit-jupiter = { module = "org.testcontainers:junit-jupiter" }
testcontainers-oracle-free = { module = "org.testcontainers:oracle-free" }
wiremock-standalone = { module = "org.wiremock:wiremock-standalone", version.ref = "wiremock" }

[plugins]
spring-boot = { id = "org.springframework.boot", version.ref = "springBoot" }
spring-dependency-management = { id = "io.spring.dependency-management", version.ref = "springDependencyManagement" }
```

#### 2. Root `settings.gradle.kts` & `build.gradle.kts`
* **`settings.gradle.kts`:** Keep existing `rootProject.name` and add `include("authz-core-model", "authz-service")`.
* **`build.gradle.kts`:** Configure Java 21 toolchain and import `SpringBootPlugin.BOM_COORDINATES` across `subprojects` with `useJUnitPlatform()`.
* **`authz-core-model/build.gradle.kts`:** `java-library` plugin with `api(libs.jackson.annotations)` and `api(libs.jakarta.validation.api)`.
* **`authz-service/build.gradle.kts`:** `org.springframework.boot` plugin depending on `project(":authz-core-model")`, the Boot 4.2.0 starters, `oracle-ojdbc11`, and the Boot 4.2.0 test starters + `testcontainers-oracle-free` + `wiremock-standalone`.

---

## 3. EEMS REST Contract & UI Bootstrap Contract

### A. EEMS REST Response (`GET {eems.base-url}/api/v1/entitlements/{userId}`)
* Queried dynamically via `RestClient` with a short-TTL Caffeine cache (`60s`); **never persisted in Oracle**.
* Users either exist in EEMS or do not (`404` or empty `grants` → `DENY`). Omit `status` and `grantId`.

```json
{
  "schemaVersion": "1.0",
  "userId": "usr_ext_78421",
  "principalType": "EXTERNAL_COUNSEL",
  "orgId": "ORG_LAW_402",
  "orgName": "Sterling & Co LLP",
  "entitlementVersion": "2026-12-12T18:30:00Z",
  "evaluatedAt": "2026-12-12T19:27:00Z",
  "expiresAt": "2027-06-12T19:27:00Z",
  "grants": [
    {
      "roles": ["EXT_DEAL_COUNSEL"],
      "capabilities": ["DEAL_NEGOTIATION_PORTAL", "DEAL_DOCUMENTS"],
      "actions": ["READ", "CREATE", "UPDATE"],
      "products": ["DELAYED_DRAW_TL", "ESCROW_MA", "BOND_CORP_HIGH_GRADE"],
      "regions": ["NAM", "EMEA"],
      "scopes": [
        {
          "scopeType": "DEAL",
          "scopeIds": ["DEAL_10045", "DEAL_10089"],
          "validUntil": "2027-06-12T19:27:00Z"
        }
      ],
      "constraints": {
        "requireContextDbVerification": true,
        "makerCheckerGroup": null
      }
    }
  ],
  "globalAttributes": {
    "soDExempt": false,
    "mfaVerified": true
  }
}
```

### B. UI Bootstrap Endpoint (`GET /api/v1/me/entitlements`)
Returns UI-ready platform, capability, and PIM/EPIM program scopes so host portals hide unauthorized menus/apps (e.g., IPA external users only receive `platforms: ["IPA_PORTAL"]` and never see Asset Servicing):

```json
{
  "userId": "usr_dlr_5521",
  "principalType": "EXTERNAL_DEALER",
  "orgId": "ORG_DLR_88",
  "platforms": ["IPA_PORTAL"],
  "capabilities": ["IPA_PORTAL", "IPA_TRANSACTION_REPORTS", "IPA_ALLOCATIONS"],
  "actionsByCapability": {
    "IPA_PORTAL": ["READ"],
    "IPA_TRANSACTION_REPORTS": ["READ", "EXPORT"],
    "IPA_ALLOCATIONS": ["READ", "CREATE"]
  },
  "products": ["IPA_PIM", "IPA_EPIM"],
  "regions": ["EMEA", "NAM"],
  "programScopes": {
    "PIM": ["PROG_USCP_01"],
    "EPIM": ["PROG_ECP_99"]
  }
}
```

---

## 4. Optional Oracle Database Schema (`Oracle 19c / 23ai`)

Create **ONLY** the two optional fine-grained context tables (no EEMS snapshot table, no `SOD_TRANSACTION_TRACKER`, no `AUTHZ_AUDIT_LOG`). Make DB/Liquibase optional via `entitlement.context-db.enabled=true` (when `false`, exclude `org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration`, `org.springframework.boot.hibernate.jpa.autoconfigure.HibernateJpaAutoConfiguration`, and `org.springframework.boot.liquibase.autoconfigure.LiquibaseAutoConfiguration`).

### `001-initial-schema.sql`

```sql
--liquibase formatted sql

--changeset entitlement-agent:001-create-oracle-tables dbms:oracle
CREATE TABLE DEAL_PARTICIPANT_CONTEXT (
    ID                  VARCHAR2(36)              NOT NULL,
    DEAL_ID             VARCHAR2(64)              NOT NULL,
    PRODUCT_CODE        VARCHAR2(64)              NOT NULL,
    REGION              VARCHAR2(16)              NOT NULL,
    PRINCIPAL_ID        VARCHAR2(128)             NOT NULL,
    ORG_ID              VARCHAR2(64)              NOT NULL,
    DEAL_ROLE           VARCHAR2(64)              NOT NULL,
    DEAL_LIFECYCLE      VARCHAR2(32)              NOT NULL,
    VALID_FROM          TIMESTAMP WITH TIME ZONE  DEFAULT SYSTIMESTAMP NOT NULL,
    EXPIRES_AT          TIMESTAMP WITH TIME ZONE,
    REVOKED_AT          TIMESTAMP WITH TIME ZONE,
    CREATED_BY          VARCHAR2(128)             NOT NULL,
    CREATED_AT          TIMESTAMP WITH TIME ZONE  DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_DEAL_PARTICIPANT_CTX PRIMARY KEY (ID),
    CONSTRAINT UQ_DEAL_PRINCIPAL_ROLE UNIQUE (DEAL_ID, PRINCIPAL_ID, DEAL_ROLE)
);

CREATE INDEX IDX_DEAL_CTX_PRINCIPAL ON DEAL_PARTICIPANT_CONTEXT (PRINCIPAL_ID, DEAL_ID, REVOKED_AT);
CREATE INDEX IDX_DEAL_CTX_EXPIRY    ON DEAL_PARTICIPANT_CONTEXT (EXPIRES_AT, REVOKED_AT);

CREATE TABLE IPA_PROGRAM_MAPPING (
    ID                  VARCHAR2(36)              NOT NULL,
    PROGRAM_ID          VARCHAR2(64)              NOT NULL,
    PROGRAM_TYPE        VARCHAR2(16)              NOT NULL,
    PARTICIPANT_ORG_ID  VARCHAR2(64)              NOT NULL,
    PRINCIPAL_ID        VARCHAR2(128),
    REGION              VARCHAR2(16)              NOT NULL,
    VALID_UNTIL         TIMESTAMP WITH TIME ZONE,
    REVOKED_AT          TIMESTAMP WITH TIME ZONE,
    CREATED_BY          VARCHAR2(128)             NOT NULL,
    CREATED_AT          TIMESTAMP WITH TIME ZONE  DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT PK_IPA_PROGRAM_MAPPING PRIMARY KEY (ID),
    CONSTRAINT CHK_IPA_PROGRAM_TYPE   CHECK (PROGRAM_TYPE IN ('PIM', 'EPIM')),
    CONSTRAINT UQ_IPA_PROGRAM_ORG_USER UNIQUE (PROGRAM_ID, PROGRAM_TYPE, PARTICIPANT_ORG_ID, PRINCIPAL_ID)
);

CREATE INDEX IDX_IPA_PROGRAM_LOOKUP ON IPA_PROGRAM_MAPPING (PROGRAM_TYPE, REGION, PARTICIPANT_ORG_ID, REVOKED_AT);
```

---

## 5. OPA Rego Policies (`opa-policies/policies/main.rego`)

Implement the 3-gate policy:
1. **Gate 1 (`matching_grants`):** Validates EEMS payload existence (`count(eems.grants) > 0`), top-level `expiresAt`, and matching `region`, `productCode` (including `IPA_PIM` and `IPA_EPIM`), `capability`, `action`, and `scopes`.
2. **Gate 2 (`fine_grained_context_valid`):** When `context_db_enabled` and `grant.constraints.requireContextDbVerification == true`, verifies `revoked == false` and non-expired `expiresAt` from Oracle.
3. **Gate 3 (`sod_control_valid`):** On `APPROVE` for `SSI_MAINTENANCE`, `PAYMENT_INITIATION`, or `KYC_SCREENING`, enforces `input.subject.userId != input.resource.makerId` using the `makerId` passed by the domain service.

```rego
package issuer.authz

import future.keywords.if
import future.keywords.in

default allow := false

allow if {
    some grant in matching_grants
    fine_grained_context_valid(grant)
    sod_control_valid
}

matching_grants contains grant if {
    eems := input.eems
    count(eems.grants) > 0
    not is_expired(object.get(eems, "expiresAt", null))

    some grant in eems.grants
    input.resource.region in grant.regions
    input.resource.productCode in grant.products
    input.capability in grant.capabilities
    input.action in grant.actions
    scope_matches(grant.scopes, input.resource)
}

scope_matches(scopes, resource) if {
    some s in scopes
    s.scopeType == "GLOBAL"
    not is_expired(object.get(s, "validUntil", null))
}

scope_matches(scopes, resource) if {
    some s in scopes
    s.scopeType == resource.scopeType
    resource.scopeId in s.scopeIds
    not is_expired(object.get(s, "validUntil", null))
}

is_expired(ts) if {
    ts != null
    ts != ""
    time.now_ns() >= time.parse_rfc3339_ns(ts)
}

fine_grained_context_valid(grant) if {
    not input.context_db_enabled
}

fine_grained_context_valid(grant) if {
    input.context_db_enabled
    not object.get(grant.constraints, "requireContextDbVerification", false)
}

fine_grained_context_valid(grant) if {
    input.context_db_enabled
    object.get(grant.constraints, "requireContextDbVerification", false)
    ctx := input.fine_grained_context
    ctx.revoked == false
    not is_expired(ctx.expiresAt)
}

sod_control_valid if {
    not requires_sod_check
}

sod_control_valid if {
    requires_sod_check
    object.get(input.eems.globalAttributes, "soDExempt", false) == true
}

sod_control_valid if {
    requires_sod_check
    input.resource.makerId != ""
    input.subject.userId != input.resource.makerId
}

requires_sod_check if {
    input.action == "APPROVE"
    input.capability in {"SSI_MAINTENANCE", "PAYMENT_INITIATION", "KYC_SCREENING"}
}
```

---

## 6. Backend Endpoints (`authz-service`) & Enums (`authz-core-model`)

* **Enums (`authz-core-model`):**
  * `PlatformCode`: `DEAL_SERVICING`, `ASSET_SERVICING`, `IPA_PORTAL`.
  * `ProductCode`: `BOND_CORP_HIGH_GRADE`, `BOND_HIGH_YIELD`, `MTN_PROGRAM`, `CP_CD_PROGRAM`, `PRIVATE_PLACEMENT`, `CONVERTIBLE_EXCHANGEABLE`, `IPA_PIM`, `IPA_EPIM`, `SYNDICATED_LOAN`, `DELAYED_DRAW_TL`, `BILATERAL_CLUB_LOAN`, `CLO_CDO`, `ABS_MBS`, `REPACK_SPV`, `ESCROW_MA`, `ESCROW_COMMERCIAL`, `COLLATERAL_SECURITY_AGENT`.
  * `Capability`: `DEAL_ORIGINATION`, `DEAL_NEGOTIATION_PORTAL`, `DEAL_DOCUMENTS`, `KYC_SCREENING`, `ACCOUNT_SETUP`, `ASSET_SERVICING_LIFECYCLE`, `SSI_MAINTENANCE`, `PAYMENT_INITIATION`, `IPA_PORTAL`, `IPA_TRANSACTION_REPORTS`, `IPA_ALLOCATIONS`, `CONTEXT_ADMIN`.
  * `Action`: `READ`, `CREATE`, `UPDATE`, `DELETE`, `APPROVE`, `EXPORT`.
* **REST APIs (`authz-service`):**
  * `POST /api/v1/authz/evaluate`: Evaluates PEP request against live/short-cached EEMS JSON, optional Oracle context DB, and OPA.
  * `GET /api/v1/me/entitlements`: Returns `UiEntitlementResponse` for host portals and the MFE.
  * `GET / POST / DELETE /api/v1/context/deals/{dealId}/participants`: Manages external deal participants with default 6-month `expiresAt` and soft revoke (`REVOKED_AT`).
  * `GET / POST / DELETE /api/v1/context/ipa-programs`: Manages `PIM` and `EPIM` program mappings by `programType` and `region`.

---

## 7. React Module Federation MFE (`entitlement-admin-mfe`)

Build `entitlement-admin-mfe` with **Vite + React 19 + TypeScript + `@originjs/vite-plugin-federation`** so any host application (**Deal Servicing**, **Asset Servicing**, **IPA Portal**) can dynamically mount the fine-grained entitlement screens or reuse entitlement guards without a separate login.

### Key MFE Design Rules
1. **Exposed Federation Modules (`vite.config.ts`):**
   * `name: 'entitlement_admin_mfe'`, `filename: 'remoteEntry.js'`
   * `exposes`:
     * `'./EntitlementAdminApp': './src/mfe/ExposedEntitlementAdmin.tsx'`
     * `'./EntitlementGuards': './src/authz/EntitlementContext.tsx'`
   * `shared`: `{ react: { singleton: true }, 'react-dom': { singleton: true } }`
2. **Host-Driven Props & Isolation (`ExposedEntitlementAdmin.tsx`):**
   * Accepts `{ apiBaseUrl, getAccessToken, initialTab, preselectedDealId, preselectedProgramType }` from the host app.
   * **No `BrowserRouter` inside the MFE** (use internal tab/modal state so host browser history is never mutated).
   * **CSS Isolation:** Scope all styles under `.entitlement-mfe-root` (or Tailwind `prefix: 'ent-'`) so host styles never collide.
3. **Host Integration Contract (Document in `entitlement-admin-mfe/README.md`):**
   * Host apps lazy-load `entitlement_admin_mfe/EntitlementAdminApp` inside `React.Suspense` + an `ErrorBoundary` so host portals remain resilient if the optional MFE or context DB is disabled.
   * Host apps use `EntitlementProvider` (`GET /api/v1/me/entitlements`) to filter top-level navigation (`hasPlatform`, `can`) and hide Asset Servicing menus from external IPA users.

---

## 8. Execution Steps for the Coding Agent

1. **Configure Existing Empty Gradle Workspace for Spring Boot 4.2.0:**
   * Inspect existing `settings.gradle(.kts)` and `build.gradle(.kts)` without overwriting `gradlew` or `gradle/wrapper/*`.
   * Add `gradle/libs.versions.toml` pinned to Spring Boot `4.2.0`, configure `settings.gradle.kts` with `authz-core-model` and `authz-service`, remove any unused root placeholder `src/` directory, and verify `./gradlew projects`.
2. **Build `authz-core-model` & OPA Rego Policies:**
   * Create shared DTOs (`EemsEntitlementResponse` without `status`/`grantId`, `UiEntitlementResponse`, `AuthzEvaluateRequest/Response`) and enums (`PlatformCode`, `ProductCode` with `IPA_PIM`/`IPA_EPIM`, `Capability`, `Action`).
   * Create `opa-policies/policies/main.rego` and `opa-policies/tests/main_test.rego`; verify with `opa test ./opa-policies` (if `opa` CLI is installed) and `./gradlew :authz-core-model:build`.
3. **Implement `authz-service` (Oracle Liquibase + RestClients + APIs):**
   * Add Oracle Liquibase changelog (`001-initial-schema.sql` with **only** `DEAL_PARTICIPANT_CONTEXT` and `IPA_PROGRAM_MAPPING`), JPA entities/repositories, conditional DB auto-config toggle (`entitlement.context-db.enabled`), CORS-enabled Spring Security 7.2 config, Caffeine-cached `EemsRestClient`, `OpaClientService`, `UiEntitlementMapper`, and REST controllers.
4. **Verify Backend with Testcontainers & Gradle Build:**
   * Write integration tests using `OracleContainer` (`gvenzl/oracle-free:23-slim-faststart`), OPA `GenericContainer`, and `WireMock` covering EEMS `404` denial, 6-month TTL expiry, `IPA_PIM` & `IPA_EPIM` scoping, Maker-Checker SoD (`userId != makerId`), and `/api/v1/me/entitlements` platform filtering.
   * Run `./gradlew clean build` and verify all tests pass.
5. **Scaffold & Build React Module Federation MFE (`entitlement-admin-mfe`):**
   * Scaffold Vite + React 19 + TypeScript + `@originjs/vite-plugin-federation` with `ExposedEntitlementAdmin.tsx`, `EntitlementContext.tsx` (`hasPlatform`, `can`, `ProtectedRoute`, `<Can/>`), `DealParticipantManager.tsx`, `IpaProgramMapper.tsx` (PIM & EPIM), and `README.md` showing host app `Suspense` + `ErrorBoundary` integration.
   * Run `npm install && npm run build` inside `entitlement-admin-mfe` to verify `dist/assets/remoteEntry.js` generates cleanly.