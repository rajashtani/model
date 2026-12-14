# Coding Agent Implementation Plan: Global Entitlement & Fine-Grained Context Service

## 1. Objective & Scope

Build a production-ready **Runtime Authorization & Fine-Grained Context Service** for **Issuer Services, Agency & Trust** (excluding ADR/DR).

The system bridges:
1. **Enterprise Entitlement Management System (EEMS — Authoritative PAP):** Queried dynamically via REST (`userId` → JSON) with **no local database persistence of EEMS entitlements**. 
2. **Open Policy Agent (OPA — PDP):** Evaluates sub-millisecond PBAC decisions combining the live/short-cached EEMS JSON response, request context, and optional fine-grained context data.
3. **Optional Fine-Grained Context Database & React Entitlement Layer:**
   * Stores **only** two optional high-cardinality relationship tables (`deal_participant_context` for 6-month TTL deal assignments and `ipa_program_mapping` for **IPA PIM & EPIM** program mappings)
   * Maker-Checker Segregation of Duties (SoD) is evaluated by OPA using the `makerId` passed directly by calling domain services (Deal Servicing / Asset Servicing).
   * Provides a `/api/v1/me/entitlements` bootstrap endpoint and React `EntitlementProvider` + menu/route guards so external users (e.g., IPA PIM/EPIM clients and dealers) only see authorized portals, menus, and actions.

---

## 2. Target Repository & Gradle Multi-Module Structure

Generate a multi-module **Gradle (Kotlin DSL)** project using **Java 21** and **Spring Boot 3.4+**:

```text
issuer-entitlement-platform/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle/libs.versions.toml
├── docker-compose.yml                  # PostgreSQL 16, OPA Server, Keycloak/Mock IdP
├── opa-policies/                       # OPA Rego Policies & Unit Tests
│   ├── policies/
│   │   ├── main.rego
│   │   ├── eems_gate.rego
│   │   ├── deal_context_gate.rego
│   │   └── sod_maker_checker.rego
│   └── tests/
│       └── main_test.rego
├── authz-core-model/                   # Shared DTOs, Product/Role/Capability Enums, EEMS JSON Contracts
│   └── src/main/java/com/bank/issuerservices/authz/model/
├── authz-service/                      # Spring Boot REST API + Liquibase + EEMS REST Client + OPA Client
│   ├── src/main/java/com/bank/issuerservices/authz/
│   │   ├── config/                     # Security (JWT), EEMS & OPA WebClients, Short-TTL Caffeine Cache
│   │   ├── controller/                 # /api/v1/authz/evaluate, /api/v1/me/entitlements, /api/v1/context/**
│   │   ├── domain/                     # JPA Entities (Optional Context DB ONLY: DealParticipant & IpaProgram)
│   │   ├── repository/                 # Spring Data JPA Repositories
│   │   └── service/                    # EemsRestClient, OpaEvaluator, ContextLookupService, UiEntitlementMapper
│   └── src/main/resources/
│       ├── application.yml
│       └── db/changelog/               # Liquibase Master & Incremental Changelogs
│           ├── db.changelog-master.yaml
│           ├── 001-initial-schema.sql
│           └── 002-seed-reference-data.sql
└── entitlement-admin-ui/               # React 19 + TypeScript + Tailwind CSS + Vite
    ├── package.json
    └── src/
        ├── authz/                      # Shared Frontend Entitlement SDK (Reusable across Portals)
        │   ├── EntitlementContext.tsx  # Loads /api/v1/me/entitlements, exposes hasPlatform/can/hasProduct
        │   ├── ProtectedRoute.tsx      # Blocks unauthorized URL routes & handles default portal redirects
        │   ├── Can.tsx                 # Conditional action/button wrapper (<Can capability="..." action="..."/>)
        │   └── SidebarMenu.tsx         # Declarative platform + capability navigation filter
        ├── api/                        # Typed API client for Context DB management
        └── pages/
            ├── DealAccessManager.tsx   # Assign/Revoke External Counsel & Clients (6-mo TTL)
            └── IpaProgramMapper.tsx    # Map Clients & Dealers to IPA PIM & EPIM Programs
```

---

## 3. EEMS REST JSON Contract (No Local Storage, No `status`, No `grantId`)

`authz-service` calls `GET {eems.base-url}/api/v1/entitlements/{userId}` and caches the response in-memory (Caffeine, configurable short TTL e.g. `60s`) without storing it in PostgreSQL.
* **User Existence Rule:** Users either exist in EEMS or do not. If EEMS returns `404 Not Found` (or empty `grants`), the user has zero entitlements and OPA returns `DENY`.
* **Clean Grant Structure:** Omit `status` and `grantId`.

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

---

## 4. Optional Database DDL & Liquibase Specification (`PostgreSQL 16`)

**IMPORTANT:**
* Only create the two optional fine-grained context tables (controlled via `entitlement.context-db.enabled=true`).

### `001-initial-schema.sql`
```sql
--liquibase formatted sql

--changeset entitlement-agent:001-create-context-tables
CREATE TABLE deal_participant_context (
    id                  UUID PRIMARY KEY,
    deal_id             VARCHAR(64)  NOT NULL,
    product_code        VARCHAR(64)  NOT NULL, -- BOND_CORP_HIGH_GRADE, DELAYED_DRAW_TL, ESCROW_MA, PRIVATE_PLACEMENT, IPA_PIM, IPA_EPIM, etc.
    region              VARCHAR(16)  NOT NULL, -- NAM, EMEA, APAC
    principal_id        VARCHAR(128) NOT NULL,
    org_id              VARCHAR(64)  NOT NULL,
    deal_role           VARCHAR(64)  NOT NULL, -- EXT_DEAL_COUNSEL, EXT_ISSUER_BORROWER_MAKER, etc.
    deal_lifecycle      VARCHAR(32)  NOT NULL, -- DRAFT, NEGOTIATION, ACTIVE, CLOSED
    valid_from          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    expires_at          TIMESTAMPTZ,           -- Mandatory 6-month TTL for external lawyers/clients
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
    program_type        VARCHAR(16)  NOT NULL, -- PIM, EPIM
    participant_org_id  VARCHAR(64)  NOT NULL, -- External Client, Issuer, or Dealer Org ID
    principal_id        VARCHAR(128),          -- Optional user-level override; NULL = org-wide
    region              VARCHAR(16)  NOT NULL, -- NAM, EMEA, APAC
    valid_until         TIMESTAMPTZ,
    revoked_at          TIMESTAMPTZ,
    created_by          VARCHAR(128) NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_ipa_program_org_user UNIQUE (program_id, program_type, participant_org_id, principal_id)
);

CREATE INDEX idx_ipa_program_lookup ON ipa_program_mapping(program_type, region, participant_org_id) WHERE revoked_at IS NULL;
```

---

## 5. OPA Rego Policies (`opa-policies/`)

### `policies/main.rego`
Implement a 3-gate evaluation pipeline against the live EEMS JSON payload:
1. **Gate 1 (`eems_grant_valid`):** User must exist in EEMS response (`count(input.eems.grants) > 0`), top-level `expiresAt` (if present) must be in the future, and at least one grant must match `region`, `product_code` (including `IPA_PIM` and `IPA_EPIM`), `capability`, `action`, and `scope` (plus scope `validUntil`).
2. **Gate 2 (`fine_grained_context_valid`):** When `input.context_db_enabled == true` and the matched grant specifies `constraints.requireContextDbVerification == true` (or external user accesses `DEAL`, `IPA_PIM_PROGRAM`, `IPA_EPIM_PROGRAM`), verify active non-revoked assignment and expiration timestamp (`expires_at`) from the optional context DB.
3. **Gate 3 (`sod_control_valid`):** When `action == "APPROVE"` on `SSI_MAINTENANCE`, `PAYMENT_INITIATION`, or `KYC_SCREENING`, enforce `input.subject.userId != input.resource.makerId` using the `makerId` supplied directly by the calling domain service (unless `input.eems.globalAttributes.soDExempt == true`).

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

## 6. Java 21 / Spring Boot 3 Backend (`authz-service`)

### Key Dependencies (`gradle/libs.versions.toml`)
* `spring-boot-starter-web`, `spring-boot-starter-webflux` (non-blocking `WebClient` calls to EEMS and OPA), `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-oauth2-resource-server`
* `liquibase-core`, `postgresql`
* `caffeine` (short-TTL in-memory cache for EEMS REST responses, e.g., `30s–60s` — **never persisted to DB**)
* `springdoc-openapi-starter-webmvc-ui`
* `testcontainers` (PostgreSQL + OPA + WireMock for EEMS REST mocking)

### Core Enums (`authz-core-model`)
* **`PlatformCode.java`:** `DEAL_SERVICING`, `ASSET_SERVICING`, `IPA_PORTAL`, `CONTEXT_ADMIN`
* **`ProductCode.java`:** `BOND_CORP_HIGH_GRADE`, `BOND_HIGH_YIELD`, `MTN_PROGRAM`, `CP_CD_PROGRAM`, `PRIVATE_PLACEMENT`, `CONVERTIBLE_EXCHANGEABLE`, `IPA_PIM`, `IPA_EPIM`, `SYNDICATED_LOAN`, `DELAYED_DRAW_TL`, `BILATERAL_CLUB_LOAN`, `CLO_CDO`, `ABS_MBS`, `REPACK_SPV`, `ESCROW_MA`, `ESCROW_COMMERCIAL`, `COLLATERAL_SECURITY_AGENT`
* **`Capability.java`:** `DEAL_ORIGINATION`, `DEAL_NEGOTIATION_PORTAL`, `DEAL_DOCUMENTS`, `KYC_SCREENING`, `ACCOUNT_SETUP`, `ASSET_SERVICING_LIFECYCLE`, `SSI_MAINTENANCE`, `PAYMENT_INITIATION`, `IPA_PORTAL`, `IPA_TRANSACTION_REPORTS`, `IPA_ALLOCATIONS`, `CONTEXT_ADMIN`
* **`Action.java`:** `READ`, `CREATE`, `UPDATE`, `DELETE`, `APPROVE`, `EXPORT`

### Core REST Endpoints to Generate
1. **Runtime Policy Enforcement Point (PEP) Evaluation:**
   * `POST /api/v1/authz/evaluate`
   * Accepts `{ userId, platform, capability, action, resource: { region, productCode, scopeType, scopeId, makerId } }`.
   * Calls `EemsRestClient.getEntitlements(userId)` (short-TTL in-memory cache; if `404` or empty grants → immediate `DENY`).
   * If `entitlement.context-db.enabled=true` and `requireContextDbVerification == true`, looks up active record in `deal_participant_context` or `ipa_program_mapping`.
   * Calls OPA `POST /v1/data/issuer/authz/allow`, logs decision to structured application/SIEM log, and returns `{ allowed, reason }`.
2. **React Frontend Bootstrap Endpoint:**
   * `GET /api/v1/me/entitlements`
   * Derives authorized `platforms` (`DEAL_SERVICING`, `ASSET_SERVICING`, `IPA_PORTAL`, `CONTEXT_ADMIN`), `capabilities`, `actionsByCapability`, `products`, `regions`, and active `dealScopes` / `programScopes` (`PIM` & `EPIM`) from the live EEMS JSON + optional context DB so the React UI can tailor menus and routes in one call.
3. **Fine-Grained Context Management APIs (Backing the Optional Admin UI):**
   * `GET /api/v1/context/deals/{dealId}/participants`
   * `POST /api/v1/context/deals/{dealId}/participants` (defaults `expiresAt = now + 6 months` for external counsel/clients)
   * `DELETE /api/v1/context/deals/{dealId}/participants/{id}` (soft revoke via `revoked_at`)
   * `GET /api/v1/context/ipa-programs?programType=PIM|EPIM&region=NAM|EMEA` & `POST /api/v1/context/ipa-programs`

---

## 7. React UI Entitlement Integration & Admin Portal (`entitlement-admin-ui`)

### A. Reusable Frontend Entitlement SDK (`src/authz/`)
Generate a reusable entitlement layer for the unified portal so external users (e.g., IPA PIM/EPIM clients and dealers) never see Asset Servicing or Deal Origination menus/routes:
1. **`EntitlementContext.tsx`:** Fetches `GET /api/v1/me/entitlements` at app startup and provides `hasPlatform(platform)`, `can(capability, action?)`, and `hasProduct(product)`.
2. **`SidebarMenu.tsx`:** Filters declarative navigation items by `hasPlatform(item.platform) && can(item.capability)`:
   * `DEAL_SERVICING` + `DEAL_NEGOTIATION_PORTAL` → Deal Origination & Negotiation
   * `ASSET_SERVICING` + `ASSET_SERVICING_LIFECYCLE` / `SSI_MAINTENANCE` → Asset Servicing & Payment Initiation
   * `IPA_PORTAL` + `IPA_PORTAL` / `IPA_TRANSACTION_REPORTS` → IPA Portal (PIM & EPIM) & Reports
   * `CONTEXT_ADMIN` + `CONTEXT_ADMIN` → Context Entitlement Admin
3. **`ProtectedRoute.tsx` & `Can.tsx`:**
   * `ProtectedRoute` redirects unauthorized direct URL hits (e.g., an external IPA user navigating to `/asset-servicing`) to `/unauthorized`, and auto-routes `/` to the user's primary authorized platform (e.g., `/ipa`).
   * `<Can capability="..." action="...">` conditionally renders action buttons (`EXPORT`, `APPROVE`, `CREATE`).
   * Global HTTP interceptor catches `403 Forbidden` responses on expired mid-session tokens/TTLs and routes to `/unauthorized` without causing an SSO login loop.

### B. Optional Context Admin Screens (`src/pages/`, gated by `CONTEXT_ADMIN`)
1. **`DealAccessManager.tsx` (External Deal Negotiation & 6-Month TTL Manager):**
   * Search by `Deal ID`, `Product` (`BOND_CORP_HIGH_GRADE`, `DELAYED_DRAW_TL`, `ESCROW_MA`, `PRIVATE_PLACEMENT`, `IPA_PIM`, `IPA_EPIM`), or `External Org`.
   * Assign Participant Form (`Principal ID`, `Org ID`, `Role`, `Deal Lifecycle`, auto-calculated **6-Month Expiry Date** with countdown badges) and one-click **Revoke Access**.
2. **`IpaProgramMapper.tsx` (IPA PIM & EPIM Program Access Manager):**
   * Filter and toggle between **PIM (`IPA_PIM`)** and **EPIM (`IPA_EPIM`)** across **NAM**, **EMEA**, and **APAC**, mapping external issuers, clients, and dealers (`participant_org_id` / `principal_id`) to programs.

---

## 8. Step-by-Step Execution Order for the Coding Agent

1. **Scaffold Gradle Multi-Module Project:** Create `settings.gradle.kts`, `gradle/libs.versions.toml`, `docker-compose.yml` (Postgres + OPA), and `authz-core-model` DTOs/enums (`EemsEntitlementResponse` with **no `status`**, **no `grantId`**, and `UiEntitlementSummary` for `/api/v1/me/entitlements`).
2. **Create OPA Rego Policies & Tests:** Implement `main.rego` evaluating live EEMS `roles + capabilities + actions + products + regions + scopes`, optional context DB TTLs, and Maker-Checker SoD (using domain-supplied `makerId`); verify with `opa test ./opa-policies`.
3. **Generate Liquibase & JPA Layer:** Implement `001-initial-schema.sql` containing **only** `deal_participant_context` and `ipa_program_mapping`.
4. **Implement EEMS REST Client, AuthZ Evaluator, UI Bootstrap & Context Services:** Build `EemsRestClient` (handling `404` as empty/denied, with short-TTL Caffeine cache), `OpaClientService`, `UiEntitlementMapper` (`/api/v1/me/entitlements`), and `ContextLookupService` (togglable via `entitlement.context-db.enabled`).
5. **Write Integration Tests:** Use Testcontainers (`PostgreSQLContainer` + OPA `GenericContainer` + WireMock for EEMS REST API) to test:
   * Internal Ops `ALLOW` vs. cross-region `DENY`.
   * Non-existent EEMS user (`404 Not Found`) → immediate `DENY`.
   * External Lawyer `ALLOW` within 6-month TTL and `DENY` after expiration.
   * External Client/Dealer `IPA_PIM` and `IPA_EPIM` program-level `ALLOW` vs. unmapped program `DENY`, plus `/api/v1/me/entitlements` returning `platforms: ["IPA_PORTAL"]` without `ASSET_SERVICING`.
   * Maker-Checker SoD `DENY` when `userId == makerId` on `SSI_MAINTENANCE` / `PAYMENT_INITIATION` approval.
6. **Scaffold React Entitlement SDK & Admin UI:** Build `EntitlementContext`, `SidebarMenu`, `ProtectedRoute`, `Can`, and the optional context management pages (`DealAccessManager`, `IpaProgramMapper`).