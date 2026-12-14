import axios from 'axios';
import type {
  AuthzEvaluateRequest,
  AuthzEvaluateResponse,
  CreateDealParticipantRequest,
  CreateIpaProgramMappingRequest,
  DealParticipant,
  IpaProgramMapping,
  UiEntitlementResponse,
} from '../types/entitlements';

const MOCK_USER_STORAGE_KEY = 'issuer_authz_mock_user';

let activeMockUser =
  typeof window !== 'undefined'
    ? window.localStorage.getItem(MOCK_USER_STORAGE_KEY) || 'usr_ops_admin'
    : 'usr_ops_admin';

let forbiddenHandler: (() => void) | null = null;

export function getActiveMockUser(): string {
  return activeMockUser;
}

export function setActiveMockUser(userId: string): void {
  activeMockUser = userId;
  if (typeof window !== 'undefined') {
    window.localStorage.setItem(MOCK_USER_STORAGE_KEY, userId);
  }
}

export function registerForbiddenHandler(handler: () => void): () => void {
  forbiddenHandler = handler;
  return () => {
    if (forbiddenHandler === handler) {
      forbiddenHandler = null;
    }
  };
}

export const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  headers: {
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use((config) => {
  if (activeMockUser) {
    config.headers.set('X-Mock-User', activeMockUser);
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isAxiosError(error) && error.response?.status === 403) {
      if (typeof window !== 'undefined' && window.location.pathname !== '/unauthorized') {
        forbiddenHandler?.();
      }
    }
    return Promise.reject(error);
  },
);

export async function fetchMyEntitlements(): Promise<UiEntitlementResponse> {
  const { data } = await apiClient.get<UiEntitlementResponse>('/api/v1/me/entitlements');
  return data;
}

export async function evaluateAuthz(
  payload: AuthzEvaluateRequest,
): Promise<AuthzEvaluateResponse> {
  const { data } = await apiClient.post<AuthzEvaluateResponse>('/api/v1/authz/evaluate', payload);
  return data;
}

export async function searchDeals(params?: {
  dealId?: string;
  productCode?: string;
  orgId?: string;
}): Promise<DealParticipant[]> {
  const { data } = await apiClient.get<DealParticipant[]>('/api/v1/context/deals', { params });
  return data;
}

export async function listDealParticipants(dealId: string): Promise<DealParticipant[]> {
  const { data } = await apiClient.get<DealParticipant[]>(
    `/api/v1/context/deals/${encodeURIComponent(dealId)}/participants`,
  );
  return data;
}

export async function assignDealParticipant(
  dealId: string,
  payload: CreateDealParticipantRequest,
): Promise<DealParticipant> {
  const { data } = await apiClient.post<DealParticipant>(
    `/api/v1/context/deals/${encodeURIComponent(dealId)}/participants`,
    payload,
  );
  return data;
}

export async function revokeDealParticipant(dealId: string, id: string): Promise<void> {
  await apiClient.delete(
    `/api/v1/context/deals/${encodeURIComponent(dealId)}/participants/${encodeURIComponent(id)}`,
  );
}

export async function listIpaPrograms(params?: {
  programType?: string;
  region?: string;
}): Promise<IpaProgramMapping[]> {
  const { data } = await apiClient.get<IpaProgramMapping[]>('/api/v1/context/ipa-programs', {
    params,
  });
  return data;
}

export async function createIpaProgram(
  payload: CreateIpaProgramMappingRequest,
): Promise<IpaProgramMapping> {
  const { data } = await apiClient.post<IpaProgramMapping>('/api/v1/context/ipa-programs', payload);
  return data;
}

export async function revokeIpaProgram(id: string): Promise<void> {
  await apiClient.delete(`/api/v1/context/ipa-programs/${encodeURIComponent(id)}`);
}
