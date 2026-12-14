import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import {
  fetchMyEntitlements,
  getActiveMockUser,
  setActiveMockUser,
} from '../api/client';
import type { PlatformCode, UiEntitlementResponse } from '../types/entitlements';

interface EntitlementContextValue {
  entitlements: UiEntitlementResponse | null;
  loading: boolean;
  error: string | null;
  persona: string;
  switchPersona: (userId: string) => void;
  refresh: () => Promise<void>;
  hasPlatform: (platform: PlatformCode | string) => boolean;
  can: (capability: string, action?: string) => boolean;
  hasProduct: (product: string) => boolean;
}

const EntitlementContext = createContext<EntitlementContextValue | undefined>(undefined);

export function EntitlementProvider({ children }: { children: ReactNode }) {
  const [persona, setPersona] = useState<string>(() => getActiveMockUser());
  const [entitlements, setEntitlements] = useState<UiEntitlementResponse | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const loadEntitlements = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchMyEntitlements();
      setEntitlements(data);
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Failed to load entitlements';
      setError(message);
      setEntitlements(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadEntitlements();
  }, [persona, loadEntitlements]);

  const switchPersona = useCallback((userId: string) => {
    setActiveMockUser(userId);
    setPersona(userId);
  }, []);

  const hasPlatform = useCallback(
    (platform: PlatformCode | string) => {
      if (!entitlements) return false;
      return entitlements.platforms.includes(platform as PlatformCode);
    },
    [entitlements],
  );

  const can = useCallback(
    (capability: string, action?: string) => {
      if (!entitlements) return false;
      if (!entitlements.capabilities.includes(capability)) return false;
      if (!action) return true;
      const allowedActions = entitlements.actionsByCapability[capability] || [];
      return allowedActions.includes(action);
    },
    [entitlements],
  );

  const hasProduct = useCallback(
    (product: string) => {
      if (!entitlements) return false;
      return entitlements.products.includes(product);
    },
    [entitlements],
  );

  const value = useMemo<EntitlementContextValue>(
    () => ({
      entitlements,
      loading,
      error,
      persona,
      switchPersona,
      refresh: loadEntitlements,
      hasPlatform,
      can,
      hasProduct,
    }),
    [entitlements, loading, error, persona, switchPersona, loadEntitlements, hasPlatform, can, hasProduct],
  );

  return <EntitlementContext.Provider value={value}>{children}</EntitlementContext.Provider>;
}

export function useEntitlements(): EntitlementContextValue {
  const ctx = useContext(EntitlementContext);
  if (!ctx) {
    throw new Error('useEntitlements must be used within an EntitlementProvider');
  }
  return ctx;
}
