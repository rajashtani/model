import { Briefcase, Landmark, Globe2, ShieldCheck } from 'lucide-react';
import type { ComponentType } from 'react';
import { NavLink } from 'react-router-dom';
import { useEntitlements } from './EntitlementContext';
import type { PlatformCode } from '../types/entitlements';

interface NavItem {
  label: string;
  to: string;
  platform: PlatformCode;
  anyCapabilities: string[];
  icon: ComponentType<{ className?: string }>;
}

const NAV_ITEMS: NavItem[] = [
  {
    label: 'Deal Origination & Negotiation',
    to: '/deal-servicing',
    platform: 'DEAL_SERVICING',
    anyCapabilities: ['DEAL_NEGOTIATION_PORTAL', 'DEAL_ORIGINATION', 'DEAL_DOCUMENTS'],
    icon: Briefcase,
  },
  {
    label: 'Asset Servicing & Payment Initiation',
    to: '/asset-servicing',
    platform: 'ASSET_SERVICING',
    anyCapabilities: ['ASSET_SERVICING_LIFECYCLE', 'SSI_MAINTENANCE', 'PAYMENT_INITIATION'],
    icon: Landmark,
  },
  {
    label: 'IPA Portal (PIM & EPIM) & Reports',
    to: '/ipa-portal',
    platform: 'IPA_PORTAL',
    anyCapabilities: ['IPA_PORTAL', 'IPA_TRANSACTION_REPORTS', 'IPA_ALLOCATIONS'],
    icon: Globe2,
  },
  {
    label: 'Context Entitlement Admin',
    to: '/context-admin',
    platform: 'CONTEXT_ADMIN',
    anyCapabilities: ['CONTEXT_ADMIN'],
    icon: ShieldCheck,
  },
];

export function SidebarMenu() {
  const { entitlements, hasPlatform, can } = useEntitlements();

  const visibleItems = NAV_ITEMS.filter(
    (item) => hasPlatform(item.platform) && item.anyCapabilities.some((cap) => can(cap)),
  );

  return (
    <aside className="flex w-72 shrink-0 flex-col border-r border-slate-200 bg-white">
      <div className="border-b border-slate-200 px-5 py-4">
        <div className="text-xs font-semibold uppercase tracking-wider text-indigo-600">
          Issuer Services &amp; Trust
        </div>
        <div className="mt-0.5 text-base font-bold text-slate-900">
          Entitlement Control Plane
        </div>
      </div>

      <nav className="flex-1 space-y-1 p-3">
        {visibleItems.length === 0 ? (
          <div className="rounded-lg border border-dashed border-slate-200 p-4 text-xs text-slate-500">
            No authorized portals available for the active principal.
          </div>
        ) : (
          visibleItems.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                className={({ isActive }) =>
                  `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                    isActive
                      ? 'bg-indigo-50 text-indigo-700'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`
                }
              >
                <Icon className="h-4 w-4 shrink-0" />
                <span>{item.label}</span>
              </NavLink>
            );
          })
        )}
      </nav>

      {entitlements && (
        <div className="border-t border-slate-200 bg-slate-50 p-4 text-xs text-slate-600">
          <div className="font-semibold text-slate-800">{entitlements.orgName || 'Unassigned Org'}</div>
          <div className="mt-1 flex flex-wrap gap-1">
            {entitlements.regions.map((region) => (
              <span
                key={region}
                className="rounded bg-slate-200 px-1.5 py-0.5 font-mono text-[11px] text-slate-700"
              >
                {region}
              </span>
            ))}
          </div>
          <div className="mt-2 text-[11px] text-slate-500">
            Principal: <span className="font-mono">{entitlements.principalType}</span>
          </div>
        </div>
      )}
    </aside>
  );
}
