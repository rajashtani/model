In modern access control architectures (standard XACML / NIST PBAC / Zero Trust models), **PAP**, **PDP**, and **PEP** are the three core components of an authorization engine, while **IAP** (or **PIP**, depending on which term you meant) handles identity enforcement or context lookup.

| Acronym | Full Name | Role in Your Issuer Services Architecture |
| --- | --- | --- |
| **PAP** | **Policy Administration Point** | **Where policies and entitlements are created and managed.** In your design, this is your **Enterprise Entitlement System**—where admins model roles/products via the UI, managers run access reviews, and offboarding rules are governed. |
| **PDP** | **Policy Decision Point** | **The "brain" that evaluates rules and returns Allow or Deny.** In your design, this is **OPA (Open Policy Agent)**. It takes the Enterprise Entitlement JSON, request attributes (Region, Product, Deal, Role), and optional context data, and makes the sub-millisecond authorization decision. |
| **PEP** | **Policy Enforcement Point** | **The "gatekeeper" that intercepts user requests and enforces the decision.** In your design, these are your **Deal Servicing, Asset Servicing, and External Portal** API gateways/microservices. When a user clicks "Initiate Payment" or opens a Deal Room, the PEP pauses the request, asks the PDP (*"Is this allowed?"*), and either executes or blocks the action. |
| **IAP** | **Identity-Aware Proxy** | **The front-door security proxy that verifies who the user is before letting traffic reach your apps.** In your design, this sits in **Tier 1 (Identity & Authentication)**—verifying Enterprise SSO tokens (for Ops/TRM) or Unique ID + MFA sessions (for external lawyers and EPIM dealers) at the network/portal edge before passing identity claims downstream. *(Note: If you meant **PIP — Policy Information Point**, that is the data source that supplies extra attributes to the PDP at runtime—such as your **Optional Fine-Grained Context DB** storing 6-month lawyer deal assignments or maker-checker IDs.)* |

---

### How They Work Together in One Request

1. **IAP (Identity-Aware Proxy):** An external lawyer logs in with Unique ID + MFA; the IAP validates their session and attaches their verified identity token (`user_id`, `org_id`).
2. **PEP (Policy Enforcement Point):** The External Deal Negotiation Portal intercepts the lawyer's request to open `Deal #104` and asks the PDP for permission.
3. **PAP (Policy Administration Point):** Behind the scenes, your Enterprise Entitlement System has already synced the lawyer's baseline permissions (`Role=EXT_DEAL_COUNSEL`, `Region=EMEA`) to the PDP.
4. **PDP (Policy Decision Point):** OPA evaluates the baseline policy (from the PAP) plus the deal assignment and 6-month expiration date (from the PIP / Context DB) and returns **`ALLOW`** or **`DENY`** back to the PEP.
