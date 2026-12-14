export type PlatformCode =
  | 'DEAL_SERVICING'
  | 'ASSET_SERVICING'
  | 'IPA_PORTAL'
  | 'CONTEXT_ADMIN';

export type ActionCode =
  | 'READ'
  | 'CREATE'
  | 'UPDATE'
  | 'DELETE'
  | 'APPROVE'
  | 'EXPORT';

export interface ProgramScopes {
  PIM: string[];
  EPIM: string[];
}

export interface UiEntitlementResponse {
  userId: string;
  orgId: string | null;
  orgName: string | null;
  principalType: string;
  platforms: PlatformCode[];
  defaultPlatform: PlatformCode | null;
  capabilities: string[];
  actionsByCapability: Record<string, string[]>;
  products: string[];
  regions: string[];
  dealScopes: string[];
  programScopes: ProgramScopes;
}

export interface DealParticipant {
  id: string;
  dealId: string;
  productCode: string;
  region: string;
  principalId: string;
  orgId: string;
  dealRole: string;
  dealLifecycle: string;
  validFrom: string;
  expiresAt: string | null;
  revokedAt: string | null;
  createdBy: string;
  createdAt: string;
}

export interface CreateDealParticipantRequest {
  productCode: string;
  region: string;
  principalId: string;
  orgId: string;
  dealRole: string;
  dealLifecycle: string;
  expiresAt?: string | null;
}

export interface IpaProgramMapping {
  id: string;
  programId: string;
  programType: 'PIM' | 'EPIM' | string;
  participantOrgId: string;
  principalId: string | null;
  region: string;
  validUntil: string | null;
  revokedAt: string | null;
  createdBy: string;
  createdAt: string;
}

export interface CreateIpaProgramMappingRequest {
  programId: string;
  programType: 'PIM' | 'EPIM';
  participantOrgId: string;
  principalId?: string | null;
  region: string;
  validUntil?: string | null;
}

export interface AuthzEvaluateRequest {
  userId: string;
  platform: string;
  capability: string;
  action: string;
  resource: {
    region: string;
    productCode: string;
    scopeType: string;
    scopeId: string;
    makerId: string;
  };
}

export interface AuthzEvaluateResponse {
  allowed: boolean;
  reason: string;
}

export const PLATFORM_ROUTES: Record<PlatformCode, string> = {
  DEAL_SERVICING: '/deal-servicing',
  ASSET_SERVICING: '/asset-servicing',
  IPA_PORTAL: '/ipa-portal',
  CONTEXT_ADMIN: '/context-admin',
};

export interface DevPersonaOption {
  userId: string;
  label: string;
  description: string;
}

export const DEV_PERSONAS: DevPersonaOption[] = [
  {
    userId: 'usr_ops_admin',
    label: 'Internal Ops Admin',
    description: 'Full access across Deal, Asset, IPA & Context Admin',
  },
  {
    userId: 'usr_ext_78421',
    label: 'External Deal Counsel',
    description: 'Sterling & Co LLP — Scoped to DEAL_10045 (6-mo TTL)',
  },
  {
    userId: 'usr_ipa_client_01',
    label: 'External IPA PIM/EPIM Client',
    description: 'Apex Global Dealers — IPA Portal PIM & EPIM only',
  },
  {
    userId: 'usr_asset_ops_nam',
    label: 'NAM Asset Ops Checker',
    description: 'Asset Servicing NAM + Maker-Checker SoD enforced',
  },
  {
    userId: 'usr_nonexistent',
    label: 'Unknown User (404 EEMS)',
    description: 'Zero grants — tests 403 / Unauthorized guard',
  },
];
