import { useEffect } from 'react';
import { BrowserRouter, Route, Routes, useNavigate } from 'react-router-dom';
import { UserCog } from 'lucide-react';
import { registerForbiddenHandler } from './api/client';
import { EntitlementProvider, useEntitlements } from './authz/EntitlementContext';
import { DefaultPlatformRedirect, ProtectedRoute } from './authz/ProtectedRoute';
import { SidebarMenu } from './authz/SidebarMenu';
import {
  AssetServicingPage,
  ContextAdminPage,
  DealServicingPage,
  IpaPortalPage,
} from './pages/PortalWorkspacePages';
import { UnauthorizedPage } from './pages/UnauthorizedPage';
import { DEV_PERSONAS } from './types/entitlements';

function TopBar() {
  const { persona, switchPersona, entitlements } = useEntitlements();

  return (
    <header className="flex h-16 items-center justify-between border-b border-slate-200 bg-white px-6">
      <div className="flex items-center gap-3">
        <span className="rounded-full bg-indigo-50 px-2.5 py-1 text-xs font-semibold text-indigo-700">
          OPA + EEMS Live
        </span>
        {entitlements && (
          <span className="text-xs text-slate-500">
            Active Capabilities:{' '}
            <strong className="text-slate-700">{entitlements.capabilities.length}</strong>
          </span>
        )}
      </div>

      <div className="flex items-center gap-3">
        <UserCog className="h-4 w-4 text-slate-500" />
        <label htmlFor="persona-switcher" className="text-xs font-medium text-slate-600">
          Dev Persona:
        </label>
        <select
          id="persona-switcher"
          value={persona}
          onChange={(e) => switchPersona(e.target.value)}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-800 shadow-2xs"
        >
          {DEV_PERSONAS.map((opt) => (
            <option key={opt.userId} value={opt.userId}>
              {opt.label} ({opt.userId})
            </option>
          ))}
        </select>
      </div>
    </header>
  );
}

function AppShell() {
  const navigate = useNavigate();

  useEffect(() => {
    return registerForbiddenHandler(() => {
      navigate('/unauthorized', { replace: true });
    });
  }, [navigate]);

  return (
    <div className="flex min-h-screen bg-slate-50">
      <SidebarMenu />
      <div className="flex min-w-0 flex-1 flex-col">
        <TopBar />
        <main className="flex-1 p-6">
          <Routes>
            <Route path="/" element={<DefaultPlatformRedirect />} />
            <Route
              path="/deal-servicing"
              element={
                <ProtectedRoute
                  platform="DEAL_SERVICING"
                  anyCapabilities={['DEAL_NEGOTIATION_PORTAL', 'DEAL_ORIGINATION', 'DEAL_DOCUMENTS']}
                >
                  <DealServicingPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/asset-servicing"
              element={
                <ProtectedRoute
                  platform="ASSET_SERVICING"
                  anyCapabilities={['ASSET_SERVICING_LIFECYCLE', 'SSI_MAINTENANCE', 'PAYMENT_INITIATION']}
                >
                  <AssetServicingPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/ipa-portal"
              element={
                <ProtectedRoute
                  platform="IPA_PORTAL"
                  anyCapabilities={['IPA_PORTAL', 'IPA_TRANSACTION_REPORTS', 'IPA_ALLOCATIONS']}
                >
                  <IpaPortalPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/context-admin"
              element={
                <ProtectedRoute platform="CONTEXT_ADMIN" capability="CONTEXT_ADMIN">
                  <ContextAdminPage />
                </ProtectedRoute>
              }
            />
            <Route path="/unauthorized" element={<UnauthorizedPage />} />
            <Route path="*" element={<DefaultPlatformRedirect />} />
          </Routes>
        </main>
      </div>
    </div>
  );
}

export function App() {
  return (
    <BrowserRouter>
      <EntitlementProvider>
        <AppShell />
      </EntitlementProvider>
    </BrowserRouter>
  );
}

export default App;
