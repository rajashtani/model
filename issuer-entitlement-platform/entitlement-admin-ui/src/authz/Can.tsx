import type { ReactNode } from 'react';
import { useEntitlements } from './EntitlementContext';

interface CanProps {
  capability: string;
  action?: string;
  fallback?: ReactNode;
  children: ReactNode;
}

export function Can({ capability, action, fallback = null, children }: CanProps) {
  const { can } = useEntitlements();
  return can(capability, action) ? <>{children}</> : <>{fallback}</>;
}
