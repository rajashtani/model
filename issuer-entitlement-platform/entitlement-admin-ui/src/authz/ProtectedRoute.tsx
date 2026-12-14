import type { ReactNode } from 'react';
import { Navigate } from 'react-router-dom';
import { useEntitlements } from './EntitlementContext';
import { PLATFORM_ROUTES, type PlatformCode } from '../types/entitlements';

interface ProtectedRouteProps {
  platform: PlatformCode;
  capability?: string;
  anyCapabilities?: string[];
  children: ReactNode;
}

export function ProtectedRoute({
  platform,
  capability,
  anyCapabilities,
  children,
}: ProtectedRouteProps) {
  const { entitlements, loading, hasPlatform, can } = useEntitlements();

  if (loading) {
    return (
      <div className="flex h-64 items-center justify-center text-sm text-slate-500">
        Verifying runtime entitlements...
      </div>
    );
  }

  if (!entitlements || !hasPlatform(platform)) {
    return <Navigate to="/unauthorized" replace />;
  }

  if (capability && !can(capability)) {
    return <Navigate to="/unauthorized" replace />;
  }

  if (anyCapabilities && anyCapabilities.length > 0 && !anyCapabilities.some((c) => can(c))) {
    return <Navigate to="/unauthorized" replace />;
  }

  return <>{children}</>;
}

export function DefaultPlatformRedirect() {
  const { entitlements, loading } = useEntitlements();

  if (loading) {
    return (
      <div className="flex h-64 items-center justify-center text-sm text-slate-500">
        Loading workspace...
      </div>
    );
  }

  const defaultPlatform = entitlements?.defaultPlatform;
  if (!defaultPlatform || !PLATFORM_ROUTES[defaultPlatform]) {
    return <Navigate to="/unauthorized" replace />;
  }

  return <Navigate to={PLATFORM_ROUTES[defaultPlatform]} replace />;
}
