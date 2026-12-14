# Coding Agent Implementation Plan: Global Entitlement & Fine-Grained Context Service (Spring Boot 4.2.0)

## 1. Objective & Scope

Build a production-ready **Runtime Authorization & Fine-Grained Context Service** for **Issuer Services, Agency & Trust** (excluding ADR/DR) in a multi-module Gradle + React monorepo using **Java 21**, **Spring Boot 4.2.0**, **OPA v1.0+**, and **React 19**.

The system bridges:
1. **Enterprise Entitlement Management System (EEMS — Authoritative PAP):** Queried dynamically via REST (`userId` -> JSON) with **no local database persistence of EEMS entitlements**.
2. **Open Policy Agent (OPA — PDP):** Evaluates sub-millisecond PBAC decisions combining the live/short-cached EEMS JSON response, request context, and optional fine-grained context data.
3. **Optional Fine-Grained Context Database & React Entitlement Layer:**
   * Stores **only** two optional high-cardinality relationship tables (`deal_participant_context` for 6-month TTL deal assignments and `ipa_program_mapping` for **IPA PIM & EPIM** program mappings).
   * Maker-Checker Segregation of Duties (SoD) is evaluated by OPA using the `makerId` passed directly by calling domain services (Deal Servicing / Asset Servicing).
   * Provides a `/api/v1/me/entitlements` bootstrap endpoint and React `EntitlementProvider` + menu/route guards so external users (e.g., IPA PIM/EPIM clients and dealers) only see authorized portals, menus, and actions.

---

## 2. Target Repository & Gradle Multi-Module Structure

Generate a multi-module **Gradle 8.14+ / 9.x (Kotlin DSL)** project using **Java 21** and **Spring Boot 4.2.0**:

**CRITICAL GRADLE KOTLIN DSL & SPRING BOOT 4 RULES:**
* In `build.gradle.kts`, always assign Java toolchain via `languageVersion.set(JavaLanguageVersion.of(21))` (never `languageVersion = ...`).
* Configure `gradle/wrapper/gradle-wrapper.properties` with `gradle-8.14.2-bin.zip` (or Gradle 9.x) to prevent Kotlin metadata protobuf errors (`Protocol message contained an invalid tag (zero)`).
* Use **Spring Boot 4 modular starters** (`spring-boot-starter-webmvc`, `spring-boot-starter-webclient`, `spring-boot-starter-jackson`, `spring-boot-starter-liquibase`, `spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`).
* Use **Jackson 3** (`tools.jackson.databind.json.JsonMapper`) for serialization while keeping `com.fasterxml.jackson.annotation.*` for DTO annotations. Avoid primitive `boolean`/`int` fields in request DTOs (use `Boolean`/`Integer`) because Jackson 3 enables `FAIL_ON_NULL_FOR_PRIMITIVES` by default.
* In tests, use `@MockitoBean` / `@MockitoSpyBean` (`org.springframework.test.context.bean.override.mockito.*`) instead of removed `@MockBean` / `@SpyBean`.

```text
issuer-entitlement-platform/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
│       └── gradle-wrapper.properties  # gradle-8.14.2-bin.zip
├── docker-compose.yml                  # PostgreSQL 16, OPA Server (v1.0+), WireMock (EEMS Stub)
├── opa-policies/                       # OPA Rego Policies & Unit Tests
│   ├── policies/
│   │   └── main.rego                   # Single consolidated policy package: issuer.authz (import rego.v1)
│   └── tests/
│       └── main_test.rego
├── authz-core-model/                   # Shared DTOs, Product/Role/Capability Enums, EEMS & UI JSON Contracts
│   ├── build.gradle.kts
│   └── src/main/java/com/bank/issuerservices/authz/model/
├── authz-service/                      # Spring Boot 4.2.0 REST API + Liquibase + EEMS & OPA Clients
│   ├── build.gradle.kts
│   ├── src/main/java/com/bank/issuerservices/authz/
│   │   ├── config/                     # Security 7 (JWT + local dev header bypass), WebClients, Caffeine Cache
│   │   ├── controller/                 # /api/v1/authz/evaluate, /api/v1/me/entitlements, /api/v1/context/**
│   │   ├── domain/                     # JPA Entities (Optional Context DB ONLY: DealParticipant & IpaProgram)
│   │   ├── repository/                 # Spring Data JPA Repositories
│   │   └── service/                    # EemsRestClient, OpaEvaluator, ContextLookupService, UiEntitlementMapper
│   └── src/main/resources/
│       ├── application.yml
│       ├── application-local.yml       # Local profile wiring WireMock EEMS, local OPA, and X-Mock-User header
│       └── db/changelog/               # Liquibase Master & Incremental Changelogs
│           ├── db.changelog-master.yaml
│           ├── 001-initial-schema.sql
│           └── 002-seed-reference-data.sql
└── entitlement-admin-ui/               # React 19 + TypeScript + Tailwind CSS v4 + Vite
    ├── package.json
    └── src/
        ├── authz/                      # Shared Frontend Entitlement SDK (Reusable across Portals)
        │   ├── EntitlementContext.tsx  # Loads /api/v1/me/entitlements, exposes hasPlatform/can/hasProduct
        │   ├── ProtectedRoute.tsx      # Blocks unauthorized URL routes & handles default portal redirects
        │   ├── Can.tsx                 # Conditional action/button wrapper (<Can capability="..." action="..."/>)
        │   └── SidebarMenu.tsx         # Declarative platform + capability navigation filter
        ├── api/                        # Typed Axios/Fetch client with 403 interceptor & X-Mock-User switcher
        └── pages/
            ├── DealAccessManager.tsx   # Assign/Revoke External Counsel & Clients (6-mo TTL)
            ├── IpaProgramMapper.tsx    # Map Clients & Dealers to IPA PIM & EPIM Programs
            └── UnauthorizedPage.tsx    # Clean 403 landing page
```

---

## 3. Gradle Version Catalog (`gradle/libs.versions.toml`)

Use this exact `libs.versions.toml` aligned with **Spring Boot 4.2.0**, **Jakarta EE 11**, **Jackson 3**, and **springdoc-openapi 3.2.1**:

```toml
[versions]
spring-boot = "4.2.0"
spring-dependency-management = "1.1.7"
springdoc = "3.2.1"
caffeine = "3.2.0"
wiremock = "3.12.1"
testcontainers = "1.20.4"

[libraries]
# Core Spring Boot 4 Modular Starters
spring-boot-starter-webmvc = { module = "org.springframework.boot:spring-boot-starter-webmvc" }
spring-boot-starter-webclient = { module = "org.springframework.boot:spring-boot-starter-webclient" }
spring-boot-starter-jackson = { module = "org.springframework.boot:spring-boot-starter-jackson" }
spring-boot-starter-data-jpa = { module = "org.springframework.boot:spring-boot-starter-data-jpa" }
spring-boot-starter-liquibase = { module = "org.springframework.boot:spring-boot-starter-liquibase" }
spring-boot-starter-security = { module = "org.springframework.boot:spring-boot-starter-security" }
spring-boot-starter-oauth2-resource-server = { module = "org.springframework.boot:spring-boot-starter-oauth2-resource-server" }
spring-boot-starter-validation = { module = "org.springframework.boot:spring-boot-starter-validation" }
spring-boot-starter-cache = { module = "org.springframework.boot:spring-boot-starter-cache" }
spring-boot-starter-actuator = { module = "org.springframework.boot:spring-boot-starter-actuator" }

# Managed Database & Caching Libraries (Versions managed by Spring Boot 4.2 BOM)
caffeine = { module = "com.github.ben-manes.caffeine:caffeine", version.ref = "caffeine" }
postgresql = { module = "org.postgresql:postgresql" }
springdoc-openapi-starter-webmvc-ui = { module = "org.springdoc:springdoc-openapi-starter-webmvc-ui", version.ref = "springdoc" }

# For authz-core-model (pure DTO/enum module without full Spring Boot starter)
jackson-annotations = { module = "com.fasterxml.jackson.core:jackson-annotations" }
jakarta-validation-api = { module = "jakarta.validation:jakarta.validation-api" }

# Modular Test Starters & Testcontainers
spring-boot-starter-test = { module = "org.springframework.boot:spring-boot-starter-test" }
spring-boot-starter-webmvc-test = { module = "org.springframework.boot:spring-boot-starter-webmvc-test" }
spring-boot-starter-data-jpa-test = { module = "org.springframework.boot:spring-boot-starter-data-jpa-test" }
spring-security-test = { module = "org.springframework.security:spring-security-test" }
wiremock-standalone = { module = "org.wiremock:wiremock-standalone", version.ref = "wiremock" }
testcontainers-junit-jupiter = { module = "org.testcontainers:junit-jupiter", version.ref = "testcontainers" }
testcontainers-postgresql = { module = "org.testcontainers:postgresql", version.ref = "testcontainers" }
h2 = { module = "com.h2database:h2" }

[plugins]
spring-boot = { id = "org.springframework.boot", version.ref = "spring-boot" }
spring-dependency-management = { id = "io.spring.dependency-management", version.ref = "spring-dependency-management" }
```

---

## 4. Wire Contracts (EEMS, OPA Input, and React Bootstrap)

### A. EEMS REST JSON Contract (No Local Storage, No `status`, No `grantId`)
`authz-service` calls `GET {eems.base-url}/api/v1/entitlements/{userId}` and caches the response in-memory (Caffeine, `60s` TTL) without persisting to PostgreSQL.
* **User Existence Rule:** If EEMS returns `404 Not Found` or empty `grants`, the user has zero entitlements and OPA returns `DENY`.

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

### B. OPA Input Contract (`POST {opa.base-url}/v1/data/issuer/authz/allow`)
`OpaClientService` sends `{ "input": { ... } }` matching this exact structure:
```json
{
  "input": {
    "context_db_enabled": true,
    "subject": { "userId": "usr_ext_78421" },
    "capability": "DEAL_NEGOTIATION_PORTAL",
    "action": "READ",
    "resource": {
      "region": "NAM",
      "productCode": "DELAYED_DRAW_TL",
      "scopeType": "DEAL",
      "scopeId": "DEAL_10045",
      "makerId": ""
    },
    "eems": { "...exact EEMS JSON payload..." },
    "fine_grained_context": {
      "found": true,
      "revoked": false,
      "expiresAt": "2027-06-12T19:27:00Z"
    }
  }
}
```

### C. React Bootstrap Contract (`GET /api/v1/me/entitlements`)
```json
{
  "userId": "usr_ext_78421",
  "orgId": "ORG_LAW_402",
  "orgName": "Sterling & Co LLP",
  "principalType": "EXTERNAL_COUNSEL",
  "platforms": ["DEAL_SERVICING"],
  "defaultPlatform": "DEAL_SERVICING",
  "capabilities": ["DEAL_NEGOTIATION_PORTAL", "DEAL_DOCUMENTS"],
  "actionsByCapability": {
    "DEAL_NEGOTIATION_PORTAL": ["READ", "CREATE", "UPDATE"],
    "DEAL_DOCUMENTS": ["READ", "CREATE", "UPDATE"]
  },
  "products": ["DELAYED_DRAW_TL", "ESCROW_MA", "BOND_CORP_HIGH_GRADE"],
  "regions": ["NAM", "EMEA"],
  "dealScopes": ["DEAL_10045", "DEAL_10089"],
  "programScopes": { "PIM": [], "EPIM": [] }
}
```

---

## 5. Optional Database DDL & Liquibase Specification (`PostgreSQL 16`)

Only create the two optional fine-grained context tables (controlled via `entitlement.context-db.enabled=true`). Include `002-seed-reference-data.sql` with sample active and expired rows for `DEAL_10045` and `IPA_PIM`/`IPA_EPIM` programs.

### `001-initial-schema.sql`
```sql
--liquibase formatted sql

--changeset entitlement-agent:001-create-context-tables
CREATE TABLE deal_participant_context (
    id                  UUID PRIMARY KEY,
    deal_id             VARCHAR(64)  NOT NULL,
    product_code        VARCHAR(64)  NOT NULL,
    region              VARCHAR(16)  NOT NULL,
    principal_id        VARCHAR(128) NOT NULL,
    org_id              VARCHAR(64)  NOT NULL,
    deal_role           VARCHAR(64)  NOT NULL,
    deal_lifecycle      VARCHAR(32)  NOT NULL,
    valid_from          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    expires_at          TIMESTAMPTZ,
    revoked_at          TIMESTAMPTZ,
    created_by          VARCHAR(128) NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_deal_principal_role UNIQUE (deal_id, principal_id, deal_role)
);

CREATE INDEX idx_deal_ctx_principal ON deal_participant_context(principal_id, deal_id) WHERE revoked_at IS NULL;
CREATE INDEX idx_deal_ctx_expiry ON deal_participant_context(expires_at) WHERE revoked_at IS NULL;

CREATE TABLE ipa_program_mapping (
    id                  UUID PRIMARY KEY,
    program_id          VARCHAR(64)  NOT NULL,
    program_type        VARCHAR(16)  NOT NULL,
    participant_org_id  VARCHAR(64)  NOT NULL,
    principal_id        VARCHAR(128),
    region              VARCHAR(16)  NOT NULL,
    valid_until         TIMESTAMPTZ,
    revoked_at          TIMESTAMPTZ,
    created_by          VARCHAR(128) NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_ipa_program_org_user UNIQUE NULLS NOT DISTINCT (program_id, program_type, participant_org_id, principal_id)
);

CREATE INDEX idx_ipa_program_lookup ON ipa_program_mapping(program_type, region, participant_org_id) WHERE revoked_at IS NULL;
```

---

## 6. OPA Rego Policies (`opa-policies/policies/main.rego`)

Use `import rego.v1` (compatible with OPA v1.0+):

```rego
package issuer.authz

import rego.v1

default allow := false

allow if {
    some grant in matching_grants
    fine_grained_context_valid(grant)
    sod_control_valid
}

# Gate 1: Live EEMS JSON Grant Evaluation (No status field, no grantId)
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

# Gate 2: Optional Fine-Grained Context DB Check (6-Month TTL & Deal / PIM / EPIM Scoping)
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
    ctx.found == true
    ctx.revoked == false
    not is_expired(ctx.expiresAt)
}

# Gate 3: Maker-Checker Segregation of Duties (SoD via Domain-Supplied makerId)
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

## 7. Java 21 / Spring Boot 4.2.0 Backend (`authz-service`)

### Core Enums (`authz-core-model`)
* **`PlatformCode.java`:** `DEAL_SERVICING`, `ASSET_SERVICING`, `IPA_PORTAL`, `CONTEXT_ADMIN`
* **`ProductCode.java`:** `BOND_CORP_HIGH_GRADE`, `BOND_HIGH_YIELD`, `MTN_PROGRAM`, `CP_CD_PROGRAM`, `PRIVATE_PLACEMENT`, `CONVERTIBLE_EXCHANGEABLE`, `IPA_PIM`, `IPA_EPIM`, `SYNDICATED_LOAN`, `DELAYED_DRAW_TL`, `BILATERAL_CLUB_LOAN`, `CLO_CDO`, `ABS_MBS`, `REPACK_SPV`, `ESCROW_MA`, `ESCROW_COMMERCIAL`, `COLLATERAL_SECURITY_AGENT`
* **`Capability.java`:** `DEAL_ORIGINATION`, `DEAL_NEGOTIATION_PORTAL`, `DEAL_DOCUMENTS`, `KYC_SCREENING`, `ACCOUNT_SETUP`, `ASSET_SERVICING_LIFECYCLE`, `SSI_MAINTENANCE`, `PAYMENT_INITIATION`, `IPA_PORTAL`, `IPA_TRANSACTION_REPORTS`, `IPA_ALLOCATIONS`, `CONTEXT_ADMIN`
* **`Action.java`:** `READ`, `CREATE`, `UPDATE`, `DELETE`, `APPROVE`, `EXPORT`

### Security & Local Dev Mode (Spring Security 7)
* In default/prod profile: validate JWT `sub` claim via `spring-boot-starter-oauth2-resource-server`.
* In `local` profile (`@Profile("local")`): allow `X-Mock-User` header (defaulting to `usr_ops_admin` if omitted) and enable CORS for `http://localhost:5173` so the React UI can switch personas seamlessly during local development.

### Core REST Endpoints
1. `POST /api/v1/authz/evaluate`: Evaluates `{ userId, platform, capability, action, resource: { region, productCode, scopeType, scopeId, makerId } }` via cached `EemsRestClient` + optional `ContextLookupService` + `OpaClientService`, logs structured JSON decision, and returns `{ allowed, reason }`.
2. `GET /api/v1/me/entitlements`: Derives authorized `platforms`, `defaultPlatform`, `capabilities`, `actionsByCapability`, `products`, `regions`, and active `dealScopes` / `programScopes` (`PIM` & `EPIM`) from live EEMS JSON + optional context DB.
3. Context Admin APIs (protected by `CONTEXT_ADMIN` capability check):
   * `GET /api/v1/context/deals/{dealId}/participants` (plus `GET /api/v1/context/deals` search endpoint by `dealId`, `productCode`, `orgId`)
   * `POST /api/v1/context/deals/{dealId}/participants` (defaults `expiresAt = now + 6 months`)
   * `DELETE /api/v1/context/deals/{dealId}/participants/{id}` (soft revoke via `revoked_at`)
   * `GET /api/v1/context/ipa-programs?programType=PIM|EPIM&region=NAM|EMEA` & `POST /api/v1/context/ipa-programs` & `DELETE /api/v1/context/ipa-programs/{id}`

---

## 8. React UI Entitlement Integration & Admin Portal (`entitlement-admin-ui`)

1. **`EntitlementContext.tsx`:** Fetches `GET /api/v1/me/entitlements` on startup/persona change and exposes `hasPlatform(platform)`, `can(capability, action?)`, and `hasProduct(product)`. Include a top-bar **Persona Switcher** (in dev mode) to test Internal Ops Admin, External Deal Counsel, and External IPA PIM/EPIM Client views immediately.
2. **`SidebarMenu.tsx`:** Filters declarative navigation items by `hasPlatform(item.platform) && can(item.capability)`:
   * `DEAL_SERVICING` + `DEAL_NEGOTIATION_PORTAL` -> Deal Origination & Negotiation
   * `ASSET_SERVICING` + `ASSET_SERVICING_LIFECYCLE` / `SSI_MAINTENANCE` -> Asset Servicing & Payment Initiation
   * `IPA_PORTAL` + `IPA_PORTAL` / `IPA_TRANSACTION_REPORTS` -> IPA Portal (PIM & EPIM) & Reports
   * `CONTEXT_ADMIN` + `CONTEXT_ADMIN` -> Context Entitlement Admin
3. **`ProtectedRoute.tsx`, `Can.tsx`, & Axios Interceptor:**
   * `ProtectedRoute` redirects unauthorized direct URL hits to `/unauthorized` and auto-routes `/` to `defaultPlatform`.
   * `<Can capability="..." action="...">` conditionally renders action buttons (`EXPORT`, `APPROVE`, `CREATE`).
   * Global HTTP interceptor catches `403 Forbidden` responses and navigates to `/unauthorized` without causing an SSO loop.
4. **Admin Pages (`DealAccessManager.tsx` & `IpaProgramMapper.tsx`):** Full CRUD wired to `/api/v1/context/**` with 6-month expiry countdown badges and PIM/EPIM region toggles.

---

## 9. Execution Order & Verification Gates

Execute in this exact sequence and run the verification commands at each stage:

1. **Scaffold Gradle Multi-Module Project & Docker Compose:** Create `settings.gradle.kts`, `build.gradle.kts` (using `languageVersion.set(JavaLanguageVersion.of(21))`), `gradle/wrapper/gradle-wrapper.properties` (`gradle-8.14.2-bin.zip`), `gradle/libs.versions.toml` (Spring Boot 4.2.0 catalog from Section 3), `docker-compose.yml` (Postgres 16, OPA `openpolicyagent/opa:latest`, WireMock with sample persona JSON stubs), and `authz-core-model`.
2. **Create OPA Rego Policies & Unit Tests:** Write `opa-policies/policies/main.rego` and `opa-policies/tests/main_test.rego`. Verify via `opa test ./opa-policies -v` (or via Docker `openpolicyagent/opa:latest test` if local `opa` CLI is not installed).
3. **Implement Backend (`authz-service`):** Create Liquibase changelogs, JPA entities/repositories, `EemsRestClient`, `ContextLookupService`, `OpaClientService` (using `WebClient` and Jackson 3 `JsonMapper`), `UiEntitlementMapper`, controllers, and Spring Security 7 configs.
4. **Write & Run Integration Tests:** Use Testcontainers (`PostgreSQLContainer`, `GenericContainer` for `openpolicyagent/opa:latest`, and `WireMockServer`) to verify all 5 scenarios:
   * Internal Ops `ALLOW` vs. cross-region `DENY`.
   * Non-existent EEMS user (`404 Not Found`) -> immediate `DENY`.
   * External Lawyer `ALLOW` within 6-month TTL and `DENY` after expiration.
   * External Client/Dealer `IPA_PIM` and `IPA_EPIM` program-level `ALLOW` vs. unmapped program `DENY`, plus `/api/v1/me/entitlements` returning `platforms: ["IPA_PORTAL"]` without `ASSET_SERVICING`.
   * Maker-Checker SoD `DENY` when `userId == makerId` on `SSI_MAINTENANCE` / `PAYMENT_INITIATION` approval.
   * Run `./gradlew test --stacktrace` and fix any compilation or test failures before proceeding.
5. **Scaffold & Build React Frontend (`entitlement-admin-ui`):** Create the Vite + React 19 + TypeScript + Tailwind CSS application, implement `src/authz/` SDK and admin pages, run `npm install && npm run build`, and fix any TypeScript or Vite build errors.
