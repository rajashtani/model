package com.bank.issuerservices.authz.model;

/**
 * Fine-grained functional capabilities mapped to their owning platform portal.
 */
public enum Capability {
    DEAL_ORIGINATION(PlatformCode.DEAL_SERVICING),
    DEAL_NEGOTIATION_PORTAL(PlatformCode.DEAL_SERVICING),
    DEAL_DOCUMENTS(PlatformCode.DEAL_SERVICING),
    KYC_SCREENING(PlatformCode.DEAL_SERVICING),
    ACCOUNT_SETUP(PlatformCode.DEAL_SERVICING),
    ASSET_SERVICING_LIFECYCLE(PlatformCode.ASSET_SERVICING),
    SSI_MAINTENANCE(PlatformCode.ASSET_SERVICING),
    PAYMENT_INITIATION(PlatformCode.ASSET_SERVICING),
    IPA_PORTAL(PlatformCode.IPA_PORTAL),
    IPA_TRANSACTION_REPORTS(PlatformCode.IPA_PORTAL),
    IPA_ALLOCATIONS(PlatformCode.IPA_PORTAL),
    CONTEXT_ADMIN(PlatformCode.CONTEXT_ADMIN);

    private final PlatformCode platform;

    Capability(PlatformCode platform) {
        this.platform = platform;
    }

    public PlatformCode getPlatform() {
        return platform;
    }
}
