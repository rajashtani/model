import { ShieldAlert } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useEntitlements } from '../authz/EntitlementContext';
import { PLATFORM_ROUTES } from '../types/entitlements';

export function UnauthorizedPage() {
  const { entitlements } = useEntitlements();
  const homeRoute =
    entitlements?.defaultPlatform && PLATFORM_ROUTES[entitlements.defaultPlatform]
      ? PLATFORM_ROUTES[entitlements.defaultPlatform]
      : null;

  return (
    <div className="mx-auto mt-16 max-w-lg rounded-2xl border border-rose-200 bg-white p-8 text-center shadow-sm">
      <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-rose-50 text-rose-600">
        <ShieldAlert className="h-6 w-6" />
      </div>
      <h1 className="mt-4 text-xl font-bold text-slate-900">403 — Access Denied</h1>
      <p className="mt-2 text-sm text-slate-600">
        Your current principal (<span className="font-mono">{entitlements?.userId || 'unknown'}</span>) does not
        hold the required EEMS capability or fine-grained context scope for this route or action.
      </p>

      {homeRoute ? (
        <Link
          to={homeRoute}
          className="mt-6 inline-flex items-center rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
        >
          Return to Authorized Portal ({entitlements?.defaultPlatform})
        </Link>
      ) : (
        <div className="mt-6 rounded-lg bg-slate-100 px-4 py-3 text-xs text-slate-600">
          No authorized platforms were returned by EEMS for this user. Switch persona in the top bar to continue.
        </div>
      )}
    </div>
  );
}
