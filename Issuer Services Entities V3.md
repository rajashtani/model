# Issuer Services (Agency & Trust) — Domain Specification

## 1.  Entities & Value Objects (Java 21)

### 1.1 Aggregate Roots & Entities

| Bounded Context | Aggregate / Entity | Attribute | Java 21 Type | Domain Semantics & Key Constraints |
| --- | --- | --- | --- | --- |
| **Deal Core** | **`Deal`** *(Aggregate Root)* | `dealId` | `UUID` | Primary identifier |
| Deal Core | `Deal` | `dealCode` | `String` | Unique external mandate reference |
| Deal Core | `Deal` | `parentDealId` | `UUID` | Nullable parent shelf, master credit agreement, or pre-restructuring deal ID |
| Deal Core | `Deal` | `dealLinkageType` | `DealLinkageType` | Non-null if and only if `parentDealId` is non-null |
| Deal Core | `Deal` | `structuralMechanics` | `StructuralMechanics` | Deal issuance/commitment structure |
| Deal Core | `Deal` | `productLine` | `ProductBusinessLine` | Trust & Agency business line |
| Deal Core | `Deal` | `bankRoles` | `Set<BankRole>` | Non-empty set of fiduciary/ministerial roles |
| Deal Core | `Deal` | `lifecyclePhase` | `DealLifecyclePhase` | Current deal phase |
| Deal Core | `Deal` | `waterfallMode` | `WaterfallMode` | Active waterfall regime |
| Deal Core | `Deal` | `tiaConflictStatus` | `TiaConflictStatus` | Trust Indenture Act / fiduciary conflict posture |
| Deal Core | `Deal` | `governingLaw` | `String` | Jurisdiction code (e.g., `US-NY`, `GB-ENG`, `LU`) |
| Deal Core | `Deal` | `clearingEcosystems` | `Set<ClearingEcosystem>` | Supported clearing/CSD/payment rails |
| Deal Core | `Deal` | `regulatoryRegimes` | `Set<RegulatoryRegime>` | Applicable securities, tax, and statutory regimes |
| Deal Core | `Deal` | `programCap` | `ProgramCap` | Non-null for `PROGRAM_SHELF_1_TO_N` and `CREDIT_LOAN_FACILITY` |
| Deal Core | `Deal` | `stpAutoIssuanceEnabled` | `boolean` | True for pre-cleared IPA programs (e.g., DTCC PIM / EPIM) |
| Deal Core | `Deal` | `shortfallHandlingPolicy` | `ShortfallPolicy` | Funding shortfall behavior on payment/event dates |
| Deal Core | `Deal` | `closingDate` | `LocalDate` | Effective / closing date |
| Deal Core | `Deal` | `reinvestmentEndDate` | `LocalDate` | Nullable structured ramp/reinvestment cutoff date |
| Deal Core | `Deal` | `maturityOrTerminationDate` | `LocalDate` | Nullable legal maturity or escrow termination date |
| Deal Core | `Deal` | `audit` | `AuditMetadata` | Audit timestamps, actors, and optimistic lock version |
| **CLM & FCC** | **`PartyMasterProfile`** *(Aggregate Root)* | `partyMasterId` | `UUID` | Global legal entity identifier across deals |
| CLM & FCC | `PartyMasterProfile` | `legalEntityName` | `String` | Verified legal entity name |
| CLM & FCC | `PartyMasterProfile` | `lei` | `String` | Nullable ISO 17442 LEI |
| CLM & FCC | `PartyMasterProfile` | `jurisdictionOfIncorporation` | `String` | ISO country/jurisdiction code |
| CLM & FCC | `PartyMasterProfile` | `kycStatus` | `KycStatus` | Global KYC/CDD lifecycle state |
| CLM & FCC | `PartyMasterProfile` | `riskRating` | `RiskRating` | Inherent risk tier |
| CLM & FCC | `PartyMasterProfile` | `pepInvolvement` | `boolean` | Politically Exposed Person flag |
| CLM & FCC | `PartyMasterProfile` | `beneficialOwnershipVerified` | `boolean` | Beneficial ownership (UBO) verification flag |
| CLM & FCC | `PartyMasterProfile` | `kycNextReviewDate` | `LocalDate` | Scheduled KYC refresh deadline |
| CLM & FCC | `PartyMasterProfile` | `lastSanctionsScreenId` | `UUID` | Nullable latest `ScreeningCheck` ID |
| CLM & FCC | `PartyMasterProfile` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **CLM & FCC** | **`DealPartyRole`** *(Aggregate Root)* | `dealPartyRoleId` | `UUID` | Primary identifier |
| CLM & FCC | `DealPartyRole` | `dealId` | `UUID` | Parent `Deal` ID |
| CLM & FCC | `DealPartyRole` | `issuanceId` | `UUID` | Nullable tranche-specific scope |
| CLM & FCC | `DealPartyRole` | `partyMasterId` | `UUID` | Linked `PartyMasterProfile` ID |
| CLM & FCC | `DealPartyRole` | `roleType` | `ExternalRoleType` | Role played by counterparty in this deal |
| CLM & FCC | `DealPartyRole` | `kycRequiredForDeal` | `boolean` | True when KYC gate applies to this role/deal |
| CLM & FCC | `DealPartyRole` | `taxFormType` | `TaxDocumentationType` | Tax certification type (`W9`, `W8BEN_E`, `W8IMY`, etc.) |
| CLM & FCC | `DealPartyRole` | `fatcaChapter4Status` | `String` | Nullable GIIN / FATCA status code |
| CLM & FCC | `DealPartyRole` | `withholdingRatePct` | `BigDecimal` | Applicable withholding tax percentage (`0.0000` to `30.0000`) |
| CLM & FCC | `DealPartyRole` | `taxCertificationExpiry` | `LocalDate` | Nullable tax form expiration date |
| CLM & FCC | `DealPartyRole` | `signatoryMandateId` | `UUID` | Nullable linked `ExternalSignatoryMandate` ID |
| CLM & FCC | `DealPartyRole` | `defaultSsiRef` | `String` | Nullable validated SSI reference |
| CLM & FCC | `DealPartyRole` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **CLM & FCC** | **`OnboardingCase`** *(Aggregate Root)* | `onboardingCaseId` | `UUID` | Primary identifier (1:1 with `Deal`) |
| CLM & FCC | `OnboardingCase` | `dealId` | `UUID` | Target `Deal` ID |
| CLM & FCC | `OnboardingCase` | `status` | `OnboardingCaseStatus` | Derived/guarded onboarding readiness state |
| CLM & FCC | `OnboardingCase` | `checklistItems` | `List<OnboardingChecklistItem>` | Child gate items (single source of truth) |
| CLM & FCC | `OnboardingCase` | `dayOneOverrideApprovalId` | `UUID` | Nullable `ApprovalTask` ID for post-closing condition waivers |
| CLM & FCC | `OnboardingCase` | `completedAt` | `Instant` | Nullable completion timestamp |
| CLM & FCC | `OnboardingCase` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **CLM & FCC** | **`OnboardingChecklistItem`** *(Child Entity)* | `checklistItemId` | `UUID` | Primary identifier |
| CLM & FCC | `OnboardingChecklistItem` | `gateCategory` | `OnboardingGateCategory` | Gate category |
| CLM & FCC | `OnboardingChecklistItem` | `targetDealPartyRoleId` | `UUID` | Nullable `DealPartyRole` ID for party-specific checks |
| CLM & FCC | `OnboardingChecklistItem` | `itemStatus` | `ChecklistItemStatus` | Check item status |
| CLM & FCC | `OnboardingChecklistItem` | `blockingTiming` | `GateBlockingTiming` | When the gate blocks progression |
| CLM & FCC | `OnboardingChecklistItem` | `postClosingDueDate` | `LocalDate` | Non-null if and only if `itemStatus` is `WAIVED_POST_CLOSING_CONDITION` |
| CLM & FCC | `OnboardingChecklistItem` | `evidenceDocumentRef` | `String` | Document/attestation ID |
| CLM & FCC | `OnboardingChecklistItem` | `verifiedBy` | `String` | Approving officer/analyst ID |
| CLM & FCC | `OnboardingChecklistItem` | `verifiedAt` | `Instant` | Nullable verification timestamp |
| **CLM & FCC** | **`ScreeningCheck`** *(Aggregate Root)* | `screeningId` | `UUID` | Primary identifier |
| CLM & FCC | `ScreeningCheck` | `dealId` | `UUID` | Parent `Deal` ID |
| CLM & FCC | `ScreeningCheck` | `subjectType` | `ScreeningSubjectType` | Screened entity/instruction type |
| CLM & FCC | `ScreeningCheck` | `subjectId` | `UUID` | Target subject ID |
| CLM & FCC | `ScreeningCheck` | `screeningScope` | `ScreeningScope` | Screening scope (`ONBOARDING_SCREENING`, `DELTA_LIST_RESCREEN`, `TRANSACTION_REALTIME_SCREENING`) |
| CLM & FCC | `ScreeningCheck` | `screeningTrigger` | `ScreeningTrigger` | Trigger reason |
| CLM & FCC | `ScreeningCheck` | `screenedPayloadHash` | `String` | SHA-256 digest of screened party/payment fields |
| CLM & FCC | `ScreeningCheck` | `status` | `ScreeningStatus` | Screening disposition state |
| CLM & FCC | `ScreeningCheck` | `matchedListSources` | `Set<String>` | Matched sanctions/watchlist sources |
| CLM & FCC | `ScreeningCheck` | `externalEngineRefId` | `String` | Sanctions engine case/alert reference |
| CLM & FCC | `ScreeningCheck` | `analystId` | `String` | Reviewing analyst ID |
| CLM & FCC | `ScreeningCheck` | `checkerId` | `String` | Nullable checker/MLRO ID (must not equal `analystId` for clearance) |
| CLM & FCC | `ScreeningCheck` | `clearanceRationale` | `String` | Mandatory justification for false positive clearance or block |
| CLM & FCC | `ScreeningCheck` | `screenedAt` | `Instant` | Execution timestamp |
| CLM & FCC | `ScreeningCheck` | `resolvedAt` | `Instant` | Nullable resolution timestamp |
| **Trust Accounting** | **`AccountOpeningRequest`** *(Aggregate Root)* | `requestId` | `UUID` | Primary identifier |
| Trust Accounting | `AccountOpeningRequest` | `dealId` | `UUID` | Parent `Deal` ID |
| Trust Accounting | `AccountOpeningRequest` | `issuanceId` | `UUID` | Nullable tranche scope |
| Trust Accounting | `AccountOpeningRequest` | `provisionedTrustAccountId` | `UUID` | Nullable; set when `TrustAccount` is activated |
| Trust Accounting | `AccountOpeningRequest` | `accountPurpose` | `AccountPurpose` | Segregated account purpose |
| Trust Accounting | `AccountOpeningRequest` | `currency` | `String` | ISO 4217 currency code (e.g., `USD`, `EUR`, `GBP`) |
| Trust Accounting | `AccountOpeningRequest` | `bookingEntityCode` | `String` | Booking legal entity/branch code |
| Trust Accounting | `AccountOpeningRequest` | `coreBankingSystem` | `CoreBankingSystem` | Target core banking/trust ledger platform |
| Trust Accounting | `AccountOpeningRequest` | `provisioningStatus` | `ProvisioningStatus` | Account provisioning lifecycle state |
| Trust Accounting | `AccountOpeningRequest` | `generatedAccountNumber` | `String` | Nullable assigned trust account number |
| Trust Accounting | `AccountOpeningRequest` | `generatedSsiRef` | `String` | Nullable generated SSI reference |
| Trust Accounting | `AccountOpeningRequest` | `approvalTaskId` | `UUID` | Linked Maker-Checker `ApprovalTask` ID |
| Trust Accounting | `AccountOpeningRequest` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **Trust Accounting** | **`TrustAccount`** *(Aggregate Root)* | `accountId` | `UUID` | Primary identifier |
| Trust Accounting | `TrustAccount` | `dealId` | `UUID` | Parent `Deal` ID |
| Trust Accounting | `TrustAccount` | `issuanceId` | `UUID` | Nullable tranche scope |
| Trust Accounting | `TrustAccount` | `accountNumber` | `String` | Unique segregated trust account number |
| Trust Accounting | `TrustAccount` | `accountPurpose` | `AccountPurpose` | Account purpose |
| Trust Accounting | `TrustAccount` | `ssiDetails` | `SettlementInstructionDetails` | Account/IBAN/BIC/clearing/FFC details |
| Trust Accounting | `TrustAccount` | `currency` | `String` | ISO 4217 currency code |
| Trust Accounting | `TrustAccount` | `clearedBalance` | `BigDecimal` | Settled ledger balance |
| Trust Accounting | `TrustAccount` | `pendingCredits` | `BigDecimal` | Expected/unsettled incoming cash |
| Trust Accounting | `TrustAccount` | `earmarkedDebits` | `BigDecimal` | Reserved cash for pending/in-flight disbursements |
| Trust Accounting | `TrustAccount` | `availableBalance` | `BigDecimal` | Derived: `clearedBalance` minus `earmarkedDebits` |
| Trust Accounting | `TrustAccount` | `accountStatus` | `TrustAccountStatus` | Operational/freeze state of the account |
| Trust Accounting | `TrustAccount` | `segregatedFiduciaryFlag` | `boolean` | Must be `true` for segregated trust/escrow accounts |
| Trust Accounting | `TrustAccount` | `overdraftFacilityAuthorized` | `boolean` | Explicit Paying Agent / Trustee advance flag |
| Trust Accounting | `TrustAccount` | `openedDate` | `LocalDate` | Account opening date |
| Trust Accounting | `TrustAccount` | `closedDate` | `LocalDate` | Nullable account closure date |
| Trust Accounting | `TrustAccount` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **Trust Accounting** | **`LedgerEntry`** *(Immutable Entity)* | `ledgerEntryId` | `UUID` | Primary identifier (strictly immutable) |
| Trust Accounting | `LedgerEntry` | `journalBatchId` | `UUID` | Balanced double-entry batch ID |
| Trust Accounting | `LedgerEntry` | `dealEventId` | `UUID` | Nullable if and only if `allocationStatus` is `UNALLOCATED_SUSPENSE` |
| Trust Accounting | `LedgerEntry` | `cashTransferInstructionId` | `UUID` | Nullable linked outbound payment instruction ID |
| Trust Accounting | `LedgerEntry` | `trustAccountId` | `UUID` | Parent `TrustAccount` ID |
| Trust Accounting | `LedgerEntry` | `entrySide` | `EntrySide` | `DEBIT` or `CREDIT` |
| Trust Accounting | `LedgerEntry` | `postingCategory` | `PostingCategory` | Accounting posting category |
| Trust Accounting | `LedgerEntry` | `allocationStatus` | `AllocationStatus` | `ALLOCATED`, `UNALLOCATED_SUSPENSE`, or `REALLOCATED` |
| Trust Accounting | `LedgerEntry` | `amount` | `BigDecimal` | Strictly positive decimal amount (`amount > 0`) |
| Trust Accounting | `LedgerEntry` | `currency` | `String` | ISO 4217 currency code |
| Trust Accounting | `LedgerEntry` | `valueDate` | `LocalDate` | Economic/settlement value date |
| Trust Accounting | `LedgerEntry` | `postingDate` | `LocalDate` | Ledger posting date |
| Trust Accounting | `LedgerEntry` | `reversalOfEntryId` | `UUID` | Non-null if and only if `postingCategory` is `REVERSAL` |
| Trust Accounting | `LedgerEntry` | `postedAt` | `Instant` | Immutable booking timestamp |
| Trust Accounting | `LedgerEntry` | `postedBy` | `String` | Posting system or user ID |
| **Deal Core** | **`Issuance`** *(Aggregate Root)* | `issuanceId` | `UUID` | Primary identifier |
| Deal Core | `Issuance` | `dealId` | `UUID` | Parent `Deal` ID |
| Deal Core | `Issuance` | `linkedPairIssuanceId` | `UUID` | Nullable 144A/Reg S pair, CP rollover link, or accordion parent |
| Deal Core | `Issuance` | `trancheOrSeriesLabel` | `String` | Tranche, series, or loan facility label |
| Deal Core | `Issuance` | `seniorityRank` | `Integer` | Nullable waterfall priority rank (`1` = highest seniority) |
| Deal Core | `Issuance` | `instrumentCategory` | `InstrumentCategory` | Security or loan tranche type |
| Deal Core | `Issuance` | `securityIdentifiers` | `SecurityIdentifiers` | Nullable ISIN/CUSIP/Common Code/SEDOL/FIGI |
| Deal Core | `Issuance` | `settlementType` | `SettlementType` | `DVP`, `RVP`, `FOP`, `DFP`, or `CASH_ONLY` |
| Deal Core | `Issuance` | `authorizedOrCommittedAmount` | `BigDecimal` | Authorized face ceiling or total lender commitment |
| Deal Core | `Issuance` | `outstandingPrincipalAmount` | `BigDecimal` | Current funded/unpaid principal (including capitalized PIK) |
| Deal Core | `Issuance` | `pikCapitalizedAmount` | `BigDecimal` | Cumulative Payment-in-Kind capitalized principal |
| Deal Core | `Issuance` | `currency` | `String` | ISO 4217 tranche currency |
| Deal Core | `Issuance` | `capCurrencyEquivalent` | `BigDecimal` | Utilized amount converted to `Deal.programCap` currency |
| Deal Core | `Issuance` | `lockedCapFxRate` | `BigDecimal` | Locked FX rate at booking (`1.00000000` if same currency) |
| Deal Core | `Issuance` | `rateConvention` | `InterestRateConvention` | Fixed/floating/RFR/PIK/day-count specification |
| Deal Core | `Issuance` | `issueOrEffectiveDate` | `LocalDate` | Issue or facility effective date |
| Deal Core | `Issuance` | `settlementDate` | `LocalDate` | Closing / initial settlement date |
| Deal Core | `Issuance` | `drawWindowStartDate` | `LocalDate` | Nullable DDTL/staged draw window start date |
| Deal Core | `Issuance` | `drawWindowEndDate` | `LocalDate` | Nullable DDTL/staged draw window expiration date |
| Deal Core | `Issuance` | `maxDrawCount` | `Integer` | Nullable maximum permitted drawdowns |
| Deal Core | `Issuance` | `minimumDrawAmount` | `BigDecimal` | Nullable minimum amount per drawdown request |
| Deal Core | `Issuance` | `reborrowingAllowed` | `boolean` | True for revolvers; false for DDTLs and term loans |
| Deal Core | `Issuance` | `maturityDate` | `LocalDate` | Legal maturity date |
| Deal Core | `Issuance` | `status` | `IssuanceStatus` | Issuance/tranche lifecycle state |
| Deal Core | `Issuance` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **Deal Core** | **`GlobalNoteCertificate`** *(Entity)* | `certificateId` | `UUID` | Primary identifier |
| Deal Core | `GlobalNoteCertificate` | `dealId` | `UUID` | Parent `Deal` ID |
| Deal Core | `GlobalNoteCertificate` | `issuanceId` | `UUID` | Nullable (null for non-issuance escrow custody asset) |
| Deal Core | `GlobalNoteCertificate` | `certificateType` | `CertificateType` | Global note, definitive, or escrow custody asset type |
| Deal Core | `GlobalNoteCertificate` | `commonSafekeeperPartyId` | `UUID` | Nullable Common Safekeeper `DealPartyRole` ID |
| Deal Core | `GlobalNoteCertificate` | `safekeepingLocation` | `String` | Vault or depository location code |
| Deal Core | `GlobalNoteCertificate` | `authorizedMaxFaceAmount` | `BigDecimal` | Maximum authorized certificate ceiling |
| Deal Core | `GlobalNoteCertificate` | `currentMarkedUpAmount` | `BigDecimal` | Current marked-up balance |
| Deal Core | `GlobalNoteCertificate` | `currency` | `String` | ISO 4217 currency code |
| Deal Core | `GlobalNoteCertificate` | `status` | `CertificateStatus` | Certificate/asset state |
| Deal Core | `GlobalNoteCertificate` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **Transaction & Settlement** | **`DealEvent`** *(Aggregate Root)* | `eventId` | `UUID` | Primary identifier |
| Transaction | `DealEvent` | `dealId` | `UUID` | Parent `Deal` ID |
| Transaction | `DealEvent` | `issuanceId` | `UUID` | Nullable tranche scope |
| Transaction | `DealEvent` | `paymentScheduleId` | `UUID` | Nullable schedule ID |
| Transaction | `DealEvent` | `eventType` | `DealEventType` | Event classification (including DDTL, prepayments, ramp-up) |
| Transaction | `DealEvent` | `instructionSource` | `InstructionSource` | Channel, STP flag, correlation ID, ingestion timestamp |
| Transaction | `DealEvent` | `eventDate` | `LocalDate` | Effective / value date |
| Transaction | `DealEvent` | `expectedAmount` | `BigDecimal` | Expected contractual funding/distribution amount |
| Transaction | `DealEvent` | `actualFundedAmount` | `BigDecimal` | Confirmed funded amount |
| Transaction | `DealEvent` | `shortfallAmount` | `BigDecimal` | Derived: maximum of `0` and (`expectedAmount` minus `actualFundedAmount`) |
| Transaction | `DealEvent` | `currency` | `String` | ISO 4217 currency code |
| Transaction | `DealEvent` | `status` | `EventStatus` | Event state (`SETTLED_POSTED` and `REVERSED` are terminal/immutable) |
| Transaction | `DealEvent` | `approvalTaskId` | `UUID` | Nullable Maker-Checker task ID |
| Transaction | `DealEvent` | `occurredAt` | `Instant` | Event creation timestamp |
| Transaction | `DealEvent` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **Transaction & Settlement** | **`CashTransferInstruction`** *(Aggregate Root)* | `instructionId` | `UUID` | Primary identifier |
| Transaction | `CashTransferInstruction` | `dealId` | `UUID` | Parent `Deal` ID |
| Transaction | `CashTransferInstruction` | `dealEventId` | `UUID` | Parent `DealEvent` ID |
| Transaction | `CashTransferInstruction` | `sourceTrustAccountId` | `UUID` | Debited `TrustAccount` ID |
| Transaction | `CashTransferInstruction` | `beneficiaryPartyRoleId` | `UUID` | Nullable `DealPartyRole` ID |
| Transaction | `CashTransferInstruction` | `beneficiaryName` | `String` | Payee legal name |
| Transaction | `CashTransferInstruction` | `beneficiarySsi` | `SettlementInstructionDetails` | Target account/IBAN/BIC/clearing details |
| Transaction | `CashTransferInstruction` | `grossAmount` | `BigDecimal` | Gross payment amount before withholding |
| Transaction | `CashTransferInstruction` | `taxWithheldAmount` | `BigDecimal` | Withheld tax amount |
| Transaction | `CashTransferInstruction` | `netTransferAmount` | `BigDecimal` | Net transfer amount (`grossAmount` minus `taxWithheldAmount`) |
| Transaction | `CashTransferInstruction` | `currency` | `String` | ISO 4217 currency code |
| Transaction | `CashTransferInstruction` | `valueDate` | `LocalDate` | Settlement value date |
| Transaction | `CashTransferInstruction` | `paymentRail` | `PaymentRail` | Outbound payment or CSD cash rail |
| Transaction | `CashTransferInstruction` | `uetr` | `UUID` | Unique End-to-End Transaction Reference |
| Transaction | `CashTransferInstruction` | `messageLogs` | `List<ExternalMessageLog>` | Outbound/inbound ISO 20022 / SWIFT message audit trail |
| Transaction | `CashTransferInstruction` | `screeningCheckId` | `UUID` | Nullable `ScreeningCheck` ID |
| Transaction | `CashTransferInstruction` | `approvalTaskId` | `UUID` | Nullable release `ApprovalTask` ID |
| Transaction | `CashTransferInstruction` | `status` | `TransferStatus` | Transfer lifecycle state |
| Transaction | `CashTransferInstruction` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **Controls & Governance** | **`ApprovalTask`** *(Aggregate Root)* | `approvalTaskId` | `UUID` | Primary identifier |
| Controls | `ApprovalTask` | `dealId` | `UUID` | Associated `Deal` ID |
| Controls | `ApprovalTask` | `targetEntityType` | `TargetEntityType` | Target entity category |
| Controls | `ApprovalTask` | `targetEntityId` | `UUID` | Target entity ID |
| Controls | `ApprovalTask` | `actionType` | `ApprovalActionType` | Governed action type |
| Controls | `ApprovalTask` | `requiredApprovalLevel` | `ApprovalLevel` | Four-eyes, six-eyes, trustee committee, or MLRO sign-off |
| Controls | `ApprovalTask` | `status` | `ApprovalTaskStatus` | Approval workflow state |
| Controls | `ApprovalTask` | `makerId` | `String` | Initiating user/system ID |
| Controls | `ApprovalTask` | `firstCheckerId` | `String` | First approver ID (must not equal `makerId`) |
| Controls | `ApprovalTask` | `secondCheckerId` | `String` | Nullable second approver ID for six-eyes tasks |
| Controls | `ApprovalTask` | `rejectionReason` | `String` | Mandatory when `status` is `REJECTED` |
| Controls | `ApprovalTask` | `payloadDigestSha256` | `String` | SHA-256 hash of proposed command payload |
| Controls | `ApprovalTask` | `payloadSnapshotJson` | `String` | Immutable snapshot of proposed payload |
| Controls | `ApprovalTask` | `requestedAt` | `Instant` | Submission timestamp |
| Controls | `ApprovalTask` | `expiresAt` | `Instant` | Nullable cutoff deadline timestamp |
| Controls | `ApprovalTask` | `decidedAt` | `Instant` | Nullable decision timestamp |
| **Controls & Governance** | **`ExternalSignatoryMandate`** *(Entity)* | `mandateId` | `UUID` | Primary identifier |
| Controls | `ExternalSignatoryMandate` | `dealId` | `UUID` | Parent `Deal` ID |
| Controls | `ExternalSignatoryMandate` | `dealPartyRoleId` | `UUID` | Linked `DealPartyRole` ID |
| Controls | `ExternalSignatoryMandate` | `signatoryName` | `String` | Authorized officer name |
| Controls | `ExternalSignatoryMandate` | `signatoryTitle` | `String` | Authorized officer title |
| Controls | `ExternalSignatoryMandate` | `signingRule` | `SigningRule` | Single, dual-officer, or joint buyer/seller instruction rule |
| Controls | `ExternalSignatoryMandate` | `callbackPhoneNumber` | `String` | Verified out-of-band callback phone number |
| Controls | `ExternalSignatoryMandate` | `validFrom` | `LocalDate` | Effective date |
| Controls | `ExternalSignatoryMandate` | `validTo` | `LocalDate` | Nullable expiration date |
| **Deal Core** | **`WaterfallRule`** *(Entity)* | `waterfallRuleId` | `UUID` | Primary identifier |
| Deal Core | `WaterfallRule` | `dealId` | `UUID` | Parent `Deal` ID |
| Deal Core | `WaterfallRule` | `waterfallMode` | `WaterfallMode` | Mode under which rule applies |
| Deal Core | `WaterfallRule` | `tierPriority` | `Integer` | Execution priority (`1..N`) |
| Deal Core | `WaterfallRule` | `targetCategory` | `WaterfallTargetType` | Waterfall tier category |
| Deal Core | `WaterfallRule` | `targetIssuanceId` | `UUID` | Nullable tranche ID |
| Deal Core | `WaterfallRule` | `targetAccountId` | `UUID` | Target `TrustAccount` ID |
| Deal Core | `WaterfallRule` | `allocationFormula` | `AllocationFormula` | Allocation calculation formula |
| Deal Core | `WaterfallRule` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **Deal Core** | **`PaymentSchedule`** *(Entity)* | `scheduleId` | `UUID` | Primary identifier |
| Deal Core | `PaymentSchedule` | `dealId` | `UUID` | Parent `Deal` ID |
| Deal Core | `PaymentSchedule` | `issuanceId` | `UUID` | Nullable tranche ID |
| Deal Core | `PaymentSchedule` | `scheduleType` | `ScheduleType` | Coupon, amortization, maturity, rate fixing, or fee schedule type |
| Deal Core | `PaymentSchedule` | `recordDate` | `LocalDate` | Nullable record date |
| Deal Core | `PaymentSchedule` | `rateResetDate` | `LocalDate` | Nullable benchmark rate reset date |
| Deal Core | `PaymentSchedule` | `fixedIndexRate` | `BigDecimal` | Nullable observed benchmark index rate |
| Deal Core | `PaymentSchedule` | `paymentDate` | `LocalDate` | Scheduled payment/action date |
| Deal Core | `PaymentSchedule` | `scheduledAmount` | `BigDecimal` | Scheduled amount |
| Deal Core | `PaymentSchedule` | `currency` | `String` | ISO 4217 currency code |
| Deal Core | `PaymentSchedule` | `status` | `ScheduleStatus` | Schedule lifecycle status |
| Deal Core | `PaymentSchedule` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **Deal Core** | **`PositionBalance`** *(Entity)* | `positionId` | `UUID` | Primary identifier |
| Deal Core | `PositionBalance` | `dealId` | `UUID` | Parent `Deal` ID |
| Deal Core | `PositionBalance` | `issuanceId` | `UUID` | Nullable tranche ID |
| Deal Core | `PositionBalance` | `trustAccountId` | `UUID` | Nullable escrow/custody account ID |
| Deal Core | `PositionBalance` | `dealPartyRoleId` | `UUID` | Linked holder/lender/beneficiary `DealPartyRole` ID |
| Deal Core | `PositionBalance` | `positionType` | `PositionType` | Position classification |
| Deal Core | `PositionBalance` | `quantityOrAmount` | `BigDecimal` | Units or principal amount |
| Deal Core | `PositionBalance` | `proRataSharePct` | `BigDecimal` | Nullable percentage share (`0.000000` to `100.000000`) |
| Deal Core | `PositionBalance` | `asOfDate` | `LocalDate` | Snapshot / valuation date |
| Deal Core | `PositionBalance` | `isRecordDateSnapshot` | `boolean` | True if frozen for record-date distribution/voting |
| Deal Core | `PositionBalance` | `audit` | `AuditMetadata` | Audit & lock metadata |
| **Deal Core** | **`FeeSchedule`** *(Entity)* | `feeScheduleId` | `UUID` | Primary identifier |
| Deal Core | `FeeSchedule` | `dealId` | `UUID` | Parent `Deal` ID |
| Deal Core | `FeeSchedule` | `issuanceId` | `UUID` | Nullable tranche-specific fee scope |
| Deal Core | `FeeSchedule` | `feeType` | `FeeType` | Fee type (acceptance, admin, ticking/unused commitment, prepayment, etc.) |
| Deal Core | `FeeSchedule` | `feeCalculationBasis` | `FeeCalculationBasis` | `OUTSTANDING_PRINCIPAL`, `UNDRAWN_COMMITMENT`, `TOTAL_COMMITMENT`, `FIXED_PER_EVENT`, or `ESCROW_BALANCE` |
| Deal Core | `FeeSchedule` | `billingFrequency` | `BillingFrequency` | Billing cadence |
| Deal Core | `FeeSchedule` | `fixedAmount` | `BigDecimal` | Nullable fixed fee amount |
| Deal Core | `FeeSchedule` | `rateBps` | `BigDecimal` | Nullable basis-point rate |
| Deal Core | `FeeSchedule` | `minimumFee` | `BigDecimal` | Nullable minimum fee floor |
| Deal Core | `FeeSchedule` | `currency` | `String` | ISO 4217 currency code |
| Deal Core | `FeeSchedule` | `settlementMode` | `FeeSettlementMode` | `WATERFALL_DEDUCTION`, `DIRECT_DEBIT_TRUST_ACCOUNT`, or `EXTERNAL_INVOICE` |
| Deal Core | `FeeSchedule` | `nextBillingDate` | `LocalDate` | Next billing/accrual settlement date |
| Deal Core | `FeeSchedule` | `audit` | `AuditMetadata` | Audit & lock metadata |

### 1.2 Value Objects (Java 21 `record` Types)

* **`ProgramCap`**: `maxProgramAmount` (`BigDecimal`), `currentUtilizedAmount` (`BigDecimal`), `currency` (`String`), `multiCurrencyCapFlag` (`boolean`), `lastRevaluedAt` (`Instant`).
* **`InterestRateConvention`**: `rateType` (`InterestRateType`), `referenceRateIndex` (`String`), `couponOrSpreadRate` (`BigDecimal`), `creditSpreadAdjustment` (`BigDecimal`), `floorRate` (`BigDecimal`), `lookbackDays` (`Integer`), `observationShiftApplied` (`boolean`), `pikToggleAllowed` (`boolean`), `dayCount` (`DayCountConvention`).
* **`SettlementInstructionDetails`**: `beneficiaryAccountOrIban` (`String`), `beneficiaryBic` (`String`), `clearingSystemCode` (`String`), `clearingMemberId` (`String`), `intermediaryBic` (`String`), `forFurtherCreditAccount` (`String`), `paymentReferenceNarrative` (`String`).
* **`ExternalMessageLog`**: `logId` (`UUID`), `direction` (`MessageDirection`), `messageStandard` (`String`), `externalMessageId` (`String`), `railStatusCode` (`String`), `railReasonCode` (`String`), `timestamp` (`Instant`).
* **`InstructionSource`**: `channelType` (`InstructionChannel`), `stpEligible` (`boolean`), `correlationId` (`String`), `receivedAt` (`Instant`).
* **`SecurityIdentifiers`**: `isin` (`String`), `cusip` (`String`), `commonCode` (`String`), `sedol` (`String`), `figi` (`String`).
* **`AuditMetadata`**: `createdBy` (`String`), `createdAt` (`Instant`), `lastModifiedBy` (`String`), `lastModifiedAt` (`Instant`), `approvedBy` (`String`), `approvedAt` (`Instant`), `optimisticLockVersion` (`Long`).

---

## 3. Complete Enums & State Machines

### 3.1 Domain Enumerations

* **`StructuralMechanics`**: `STANDALONE_1_TO_1`, `PROGRAM_SHELF_1_TO_N`, `CREDIT_LOAN_FACILITY`, `MULTI_TRANCHE_STRUCTURED`, `NON_ISSUANCE_CUSTODY_ESCROW`
* **`ProductBusinessLine`**: `CONVENTIONAL_DEBT`, `MONEY_MARKETS_IPA`, `STRUCTURED_FINANCE`, `SYNDICATED_LOANS`, `ESCROW_MA`, `RESTRUCTURING_DEFAULT`
* **`BankRole`**: `INDENTURE_TRUSTEE`, `FISCAL_AGENT`, `PRINCIPAL_PAYING_AGENT`, `IPA`, `FACILITY_AGENT`, `COLLATERAL_AGENT`, `ACCOUNT_BANK`, `ESCROW_AGENT`, `CALCULATION_AGENT`
* **`DealLinkageType`**: `SHELF_TAKEDOWN`, `INCREMENTAL_ACCORDION`, `RESTRUCTURING_SPINOFF`, `SUPPLEMENTAL_INDENTURE`, `SUB_ESCROW`
* **`DealLifecyclePhase`**: `PIPELINE`, `ONBOARDING`, `PRE_CLOSING`, `ACTIVE`, `AMORTIZATION_PERIOD`, `IN_DEFAULT_WORKOUT`, `MATURED_CLOSED`, `TERMINATED`
* **`WaterfallMode`**: `NORMAL_PRE_DEFAULT`, `OC_IC_DIVERSION_CURE`, `ACCELERATED_POST_DEFAULT`, `NOT_APPLICABLE`
* **`TiaConflictStatus`**: `CLEAR`, `MONITORING_DUAL_ROLE`, `POST_DEFAULT_90DAY_CURE_ACTIVE`, `RESIGNATION_REQUIRED`
* **`ShortfallPolicy`**: `HOLD_AND_NOTIFY`, `PARTIAL_PRO_RATA`, `DRAW_RESERVE_ACCOUNT`, `AUTHORIZE_AGENT_ADVANCE`, `TRIGGER_EOD_NOTICE`
* **`OnboardingCaseStatus`**: `NOT_STARTED`, `IN_PROGRESS`, `BLOCKED_COMPLIANCE`, `CONDITIONAL_APPROVAL`, `READY_FOR_CLOSING`, `COMPLETED`
* **`OnboardingGateCategory`**: `CONFLICT_OF_INTEREST`, `GOVERNING_DOCUMENTS`, `FEE_LETTER_EXECUTED`, `TAX_DOCUMENTATION`, `LEGAL_OPINION_INCUMBENCY`, `KYC_CDD`, `SANCTIONS_SCREENING`, `SSI_CALLBACK_VERIFIED`, `TRUST_ACCOUNTS_OPENED`
* **`ChecklistItemStatus`**: `PENDING`, `IN_REVIEW`, `PASSED`, `FAILED`, `WAIVED_POST_CLOSING_CONDITION`, `NOT_APPLICABLE`
* **`GateBlockingTiming`**: `BLOCKS_ACCOUNT_OPENING`, `BLOCKS_CLOSING_ACTIVATION`, `POST_CLOSING_COVENANT`
* **`KycStatus`**: `NOT_INITIATED`, `PENDING_CDD`, `APPROVED`, `CONDITIONAL_EDD`, `REFRESH_DUE`, `EXPIRED`, `REJECTED`
* **`RiskRating`**: `LOW`, `MEDIUM`, `HIGH`, `PROHIBITED`
* **`TaxDocumentationType`**: `W9`, `W8BEN_E`, `W8IMY`, `W8ECI`, `CRS_SELF_CERT`, `EXEMPT_SOVEREIGN`, `PENDING`
* **`ScreeningSubjectType`**: `PARTY_MASTER`, `DEAL_PARTY_ROLE`, `CASH_TRANSFER_INSTRUCTION`, `SECURITY_SETTLEMENT`, `DEAL_EVENT`
* **`ScreeningScope`**: `ONBOARDING_SCREENING`, `DELTA_LIST_RESCREEN`, `TRANSACTION_REALTIME_SCREENING`
* **`ScreeningTrigger`**: `NEW_PARTY_ONBOARDING`, `THIRD_PARTY_OUTBOUND_WIRE`, `HIGH_RISK_JURISDICTION_CORRIDOR`, `SSI_CHANGE`, `SANCTIONS_LIST_DELTA`, `STP_EXEMPT_INTERNAL_SWEEP`
* **`ScreeningStatus`**: `PENDING`, `CLEAR`, `POTENTIAL_HIT`, `ESCALATED_MLRO`, `CONFIRMED_MATCH_BLOCKED`, `FALSE_POSITIVE_CLEARED`
* **`ProvisioningStatus`**: `DRAFT`, `AWAITING_COMPLIANCE_GATES`, `PENDING_MAKER_CHECKER`, `SUBMITTED_CORE_BANKING`, `SSI_GENERATED`, `ACTIVE`, `REJECTED`, `CANCELLED`
* **`AccountPurpose`**: `PRINCIPAL_COLLECTION`, `INTEREST_COLLECTION`, `INTEREST_RESERVE`, `EXPENSE_WATERFALL`, `ESCROW_HOLDBACK`, `CUSTODY_SAFEKEEPING`, `ISSUANCE_PROCEEDS_CLEARING`, `SUSPENSE_UNALLOCATED`
* **`TrustAccountStatus`**: `ACTIVE`, `FROZEN_SANCTIONS`, `FROZEN_LEGAL_HOLD`, `CLOSING_SWEEP_PENDING`, `CLOSED`
* **`InstrumentCategory`**: `FIXED_INCOME_NOTE`, `COMMERCIAL_PAPER_DISCOUNT`, `REVOLVING_CREDIT_TRANCHE`, `TERM_LOAN_TRANCHE`, `LETTER_OF_CREDIT`
* **`FeeCalculationBasis`**: `OUTSTANDING_PRINCIPAL`, `UNDRAWN_COMMITMENT`, `TOTAL_COMMITMENT`, `FIXED_PER_EVENT`, `ESCROW_BALANCE`
* **`DealEventType`**: `NEW_ISSUANCE_CLOSING`, `CP_ROLLOVER_NET`, `LOAN_DRAWDOWN`, `DELAYED_DRAW_FUNDING`, `COMMITMENT_REDUCTION`, `VOLUNTARY_PREPAYMENT`, `MANDATORY_PREPAYMENT`, `INCREMENTAL_TRANCHE_ADDITION`, `RAMP_UP_ASSET_FUNDING`, `COUPON_INTEREST_PAYMENT`, `SCHEDULED_AMORTIZATION`, `OPTIONAL_REDEMPTION_CALL`, `MATURITY_REDEMPTION`, `WATERFALL_DISTRIBUTION`, `ESCROW_RELEASE`, `TAX_REMITTANCE`, `NOTICE_OF_DEFAULT`, `CONSENT_SOLICITATION`
* **`EventStatus`**: `SCHEDULED`, `AWAITING_FUNDING`, `PARTIALLY_FUNDED_SHORTFALL`, `FUNDED_READY_TO_CALCULATE`, `APPROVED_FOR_DISBURSEMENT`, `DISBURSING`, `SETTLED_POSTED`, `CANCELLED`, `REVERSED`
* **`TransferStatus`**: `CREATED`, `PENDING_SANCTIONS_SCREENING`, `SANCTIONS_HIT_HELD`, `SANCTIONS_BLOCKED`, `PENDING_MAKER_CHECKER`, `QUEUED_FOR_RELEASE`, `SENT_TO_RAIL`, `ACKED_BY_RAIL`, `SETTLED_CONFIRMED`, `NACKED_REJECTED`, `RETURNED_RECALLED`
* **`ApprovalActionType`**: `ACTIVATE_DEAL`, `WAIVE_ONBOARDING_GATE`, `OPEN_TRUST_ACCOUNT`, `TRANSITION_DEFAULT`, `OVERRIDE_PROGRAM_CAP`, `RELEASE_ESCROW`, `APPROVE_WATERFALL_CALC`, `APPROVE_DRAWDOWN_REQUEST`, `APPROVE_COMMITMENT_REDUCTION_OR_PREPAYMENT`, `RELEASE_PAYMENT_BATCH`, `POST_LEDGER_REVERSAL`
* **`ApprovalLevel`**: `FOUR_EYES_STANDARD`, `SIX_EYES_HIGH_VALUE`, `FIDUCIARY_TRUSTEE_COMMITTEE`, `FCC_MLRO_SIGNOFF`
* **`ApprovalTaskStatus`**: `PENDING_CHECKER_1`, `PENDING_CHECKER_2`, `APPROVED`, `REJECTED`, `RECALLED`, `EXPIRED`

### 3.2 Key State Machine Transitions & Guards

1. **`OnboardingCase.status`**:
* `NOT_STARTED` to `IN_PROGRESS`: Initialized when `Deal` enters `ONBOARDING`.
* `IN_PROGRESS` to `BLOCKED_COMPLIANCE`: Any gate fails, required KYC is `REJECTED` or `EXPIRED`, or a `ScreeningCheck` hits `CONFIRMED_MATCH_BLOCKED` or `ESCALATED_MLRO`.
* `IN_PROGRESS` to `READY_FOR_CLOSING`: All `BLOCKS_CLOSING_ACTIVATION` items are `PASSED`, required party KYC/tax certifications are valid through `closingDate`, and required `TrustAccount`s are `ACTIVE` (or `stpAutoIssuanceEnabled` is `true` for pre-cleared IPA programs).
* `IN_PROGRESS` to `CONDITIONAL_APPROVAL`: Non-regulatory gates are waived via an approved `WAIVE_ONBOARDING_GATE` `ApprovalTask` with a `postClosingDueDate`; KYC, sanctions, and conflict gates must still be `PASSED`.
* `READY_FOR_CLOSING` or `CONDITIONAL_APPROVAL` to `COMPLETED`: Automatically completed when `Deal.lifecyclePhase` becomes `ACTIVE`.


2. **`AccountOpeningRequest.provisioningStatus`**:
* `DRAFT` to `AWAITING_COMPLIANCE_GATES` to `PENDING_MAKER_CHECKER` (requires conflict, KYC, and sanctions gates to pass) to `SUBMITTED_CORE_BANKING` (requires approved `OPEN_TRUST_ACCOUNT` `ApprovalTask` where `firstCheckerId` is not equal to `makerId`) to `SSI_GENERATED` to `ACTIVE` (creates segregated `TrustAccount`).


3. **`CashTransferInstruction.status`**:
* `CREATED` to `PENDING_SANCTIONS_SCREENING` (computes `screenedPayloadHash` and runs `ScreeningCheck`).
* `PENDING_SANCTIONS_SCREENING` to `PENDING_MAKER_CHECKER` (requires `CLEAR` or `FALSE_POSITIVE_CLEARED` with `checkerId` not equal to `analystId` and matching payload hash) or `SANCTIONS_HIT_HELD` to `SANCTIONS_BLOCKED`.
* `PENDING_MAKER_CHECKER` to `QUEUED_FOR_RELEASE` (requires approved `ApprovalTask`, `ExternalSignatoryMandate` compliance where applicable, and sufficient `availableBalance` or authorized overdraft).
* `QUEUED_FOR_RELEASE` to `SENT_TO_RAIL` to `ACKED_BY_RAIL` to `SETTLED_CONFIRMED` (or `NACKED_REJECTED` / `RETURNED_RECALLED`).


4. **`Deal.lifecyclePhase`**:
* `PRE_CLOSING` to `ACTIVE`: Requires `OnboardingCase.status` in (`READY_FOR_CLOSING`, `CONDITIONAL_APPROVAL`) and approved `ACTIVATE_DEAL` `ApprovalTask`.
* `ACTIVE` to `IN_DEFAULT_WORKOUT`: Sets `waterfallMode` to `ACCELERATED_POST_DEFAULT` and evaluates `tiaConflictStatus` if `TIA_1939` applies.



---

## 4. Double-Entry Trust Accounting Matrix

Every `LedgerEntry` belongs to a balanced `journalBatchId` where total `DEBIT` equals total `CREDIT` per currency. Outbound disbursements move funds from the segregated trust account into a clearing/settlement transit bucket (`TRANSIT_CLEARING`) upon rail dispatch, then clear upon confirmation.

| Event / Accounting Flow | Debit Account (`DEBIT`) | Credit Account (`CREDIT`) | `PostingCategory` |
| --- | --- | --- | --- |
| **Unidentified Incoming Wire (Suspense Intake)** | `SUSPENSE_UNALLOCATED` (`TrustAccount`) | `EXTERNAL_NOSTRO_CORRESPONDENT` | `SUSPENSE_RECEIPT` |
| **Suspense Reallocation to Specific Event** | `PRINCIPAL_COLLECTION` or `INTEREST_COLLECTION` (`TrustAccount`) | `SUSPENSE_UNALLOCATED` (`TrustAccount`) | `SUSPENSE_RECEIPT` / `REALLOCATED` |
| **New Issuance / Loan Drawdown / Delayed Draw Funding** | `ISSUANCE_PROCEEDS_CLEARING` or `PRINCIPAL_COLLECTION` (`TrustAccount`) | `ISSUER_OR_LENDER_FUNDING_CLEARING` | `PRINCIPAL_RECEIPT` |
| **Delayed Draw / Loan Proceeds Disbursement to Borrower** | `BORROWER_DISBURSEMENT_TRANSIT` | `PRINCIPAL_COLLECTION` or `ISSUANCE_PROCEEDS_CLEARING` (`TrustAccount`) | `PRINCIPAL_PAYOUT` |
| **Coupon / Interest Funding by Issuer / Borrower** | `INTEREST_COLLECTION` (`TrustAccount`) | `ISSUER_OR_BORROWER_FUNDING_CLEARING` | `INTEREST_RECEIPT` |
| **Coupon / Interest Distribution to Holders (Net of Tax)** | `HOLDER_DISTRIBUTION_TRANSIT` | `INTEREST_COLLECTION` (`TrustAccount`) | `INTEREST_PAYOUT` |
| **Tax Withholding Deducted at Source** | `TAX_WITHHOLDING_CLEARING` | `INTEREST_COLLECTION` or `ESCROW_HOLDBACK` (`TrustAccount`) | `TAX_WITHHOLDING` |
| **Voluntary / Mandatory Prepayment or Amortization** | `HOLDER_PRINCIPAL_TRANSIT` | `PRINCIPAL_COLLECTION` (`TrustAccount`) | `PRINCIPAL_PAYOUT` |
| **Escrow Deposit / Staged Milestone Release** | `ESCROW_RELEASE_TRANSIT` | `ESCROW_HOLDBACK` (`TrustAccount`) | `ESCROW_RELEASE` |
| **Trustee / Facility Fee Deduction (Waterfall / Trust)** | `BANK_FEE_INCOME_CLEARING` | `EXPENSE_WATERFALL` or `INTEREST_COLLECTION` (`TrustAccount`) | `FEE_DEDUCTION` |
| **Ledger Error Correction (Immutable Reversal)** | Counter-side of original entry (`reversalOfEntryId` set) | Original side of entry (`reversalOfEntryId` set) | `REVERSAL` |

---

## 5. Core Invariants & Validation Rules

1. **Segregated Fiduciary Integrity:** `TrustAccount.segregatedFiduciaryFlag` must be `true`. Commingling trust funds with bank proprietary operating balances is prohibited.
2. **Double-Entry Zero-Sum & Immutability:** `LedgerEntry` records are append-only and never mutated or deleted. Within each `journalBatchId` and `currency`, the sum of `DEBIT` amounts must equal the sum of `CREDIT` amounts, and every `LedgerEntry.amount` must be strictly greater than zero.
3. **Suspense Allocation Constraint:** `LedgerEntry.dealEventId` is null if and only if `allocationStatus` is `UNALLOCATED_SUSPENSE`. `LedgerEntry.reversalOfEntryId` is non-null if and only if `postingCategory` is `REVERSAL`.
4. **Delayed Draw & Commitment Guards:**
* For `DELAYED_DRAW_FUNDING`, `eventDate` must fall within `[drawWindowStartDate, drawWindowEndDate]` (when set), total draws must be less than `maxDrawCount` (when set), and the requested draw must be greater than or equal to `minimumDrawAmount` (when set).
* For any new draw or issuance under a capped facility/shelf, `currentUtilizedAmount` plus `capCurrencyEquivalent` must be less than or equal to `maxProgramAmount` unless an approved `OVERRIDE_PROGRAM_CAP` `ApprovalTask` is active.
* When `reborrowingAllowed` is `false`, repaid or cancelled principal permanently reduces available undrawn/re-borrowable capacity.
5. **Maker-Checker & Four/Six-Eyes Separation of Duties:** For any `ApprovalTask`, `firstCheckerId` must not equal `makerId`. For `SIX_EYES_HIGH_VALUE`, `secondCheckerId` must be present and must not equal either `makerId` or `firstCheckerId`. Any change to the underlying payload invalidates `payloadDigestSha256` and requires re-approval.
6. **Sanctions Payload Binding:** A `CashTransferInstruction` cannot move to `QUEUED_FOR_RELEASE` unless its linked `ScreeningCheck` is `CLEAR` or `FALSE_POSITIVE_CLEARED` (with `checkerId` not equal to `analystId` and `clearanceRationale` populated) and its `screenedPayloadHash` matches the current instruction payload.