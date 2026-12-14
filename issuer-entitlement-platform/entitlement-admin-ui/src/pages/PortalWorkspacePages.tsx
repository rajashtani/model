import { useState } from 'react';
import { CheckCircle2, Download, FilePlus2, ShieldCheck, XCircle } from 'lucide-react';
import { evaluateAuthz } from '../api/client';
import { Can } from '../authz/Can';
import { useEntitlements } from '../authz/EntitlementContext';
import type { AuthzEvaluateResponse } from '../types/entitlements';
import { DealAccessManager } from './DealAccessManager';
import { IpaProgramMapper } from './IpaProgramMapper';

export function DealServicingPage() {
  const { entitlements } = useEntitlements();

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Deal Origination &amp; Negotiation Portal</h1>
          <p className="text-sm text-slate-500">
            Authorized Deal Scopes &amp; Document Workflows (Agency, Syndicated Loans, Escrow &amp; Bonds)
          </p>
        </div>
        <div className="flex gap-2">
          <Can capability="DEAL_NEGOTIATION_PORTAL" action="CREATE">
            <button
              type="button"
              className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3.5 py-2 text-sm font-medium text-white hover:bg-indigo-700"
            >
              <FilePlus2 className="h-4 w-4" />
              New Negotiation Term Sheet
            </button>
          </Can>
          <Can capability="DEAL_DOCUMENTS" action="EXPORT">
            <button
              type="button"
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              <Download className="h-4 w-4" />
              Export Closing Binder
            </button>
          </Can>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <h3 className="text-sm font-semibold text-slate-800">Active Deal Scopes</h3>
          <div className="mt-3 flex flex-wrap gap-2">
            {entitlements?.dealScopes.length ? (
              entitlements.dealScopes.map((dealId) => (
                <span
                  key={dealId}
                  className="rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1 font-mono text-xs font-semibold text-indigo-700"
                >
                  {dealId}
                </span>
              ))
            ) : (
              <span className="text-xs text-slate-500">Global scope (internal operations) or no active deals</span>
            )}
          </div>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <h3 className="text-sm font-semibold text-slate-800">Authorized Products</h3>
          <div className="mt-3 flex flex-wrap gap-1.5">
            {entitlements?.products.map((product) => (
              <span
                key={product}
                className="rounded bg-slate-100 px-2 py-0.5 font-mono text-xs text-slate-700"
              >
                {product}
              </span>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

export function AssetServicingPage() {
  const { entitlements } = useEntitlements();
  const [makerId, setMakerId] = useState(entitlements?.userId || 'usr_asset_ops_nam');
  const [decision, setDecision] = useState<AuthzEvaluateResponse | null>(null);
  const [testing, setTesting] = useState(false);

  async function testSodApproval() {
    if (!entitlements) return;
    setTesting(true);
    try {
      const res = await evaluateAuthz({
        userId: entitlements.userId,
        platform: 'ASSET_SERVICING',
        capability: 'SSI_MAINTENANCE',
        action: 'APPROVE',
        resource: {
          region: entitlements.regions[0] || 'NAM',
          productCode: entitlements.products[0] || 'BOND_CORP_HIGH_GRADE',
          scopeType: 'GLOBAL',
          scopeId: '*',
          makerId,
        },
      });
      setDecision(res);
    } finally {
      setTesting(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Asset Servicing &amp; Payment Initiation</h1>
          <p className="text-sm text-slate-500">
            Lifecycle events, SSI maintenance, and OPA Maker-Checker Segregation of Duties (SoD)
          </p>
        </div>
        <div className="flex gap-2">
          <Can capability="SSI_MAINTENANCE" action="APPROVE">
            <button
              type="button"
              onClick={() => void testSodApproval()}
              disabled={testing}
              className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3.5 py-2 text-sm font-medium text-white hover:bg-indigo-700"
            >
              <ShieldCheck className="h-4 w-4" />
              Test SSI Approval (OPA SoD)
            </button>
          </Can>
        </div>
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-4">
        <h3 className="text-sm font-semibold text-slate-800">
          Maker-Checker Segregation of Duties Verifier
        </h3>
        <div className="flex flex-wrap items-end gap-3">
          <div className="w-72">
            <label className="block text-xs font-medium text-slate-600">
              Domain-Supplied makerId
            </label>
            <input
              value={makerId}
              onChange={(e) => setMakerId(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 font-mono text-sm"
            />
          </div>
          <button
            type="button"
            onClick={() => void testSodApproval()}
            disabled={testing}
            className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
          >
            {testing ? 'Evaluating...' : 'Evaluate OPA Decision'}
          </button>
        </div>

        {decision && (
          <div
            className={`flex items-center gap-2 rounded-lg border px-4 py-3 text-sm ${
              decision.allowed
                ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
                : 'border-rose-200 bg-rose-50 text-rose-800'
            }`}
          >
            {decision.allowed ? (
              <CheckCircle2 className="h-4 w-4 shrink-0" />
            ) : (
              <XCircle className="h-4 w-4 shrink-0" />
            )}
            <span>
              Decision: <strong>{decision.allowed ? 'ALLOW' : 'DENY'}</strong> ({decision.reason})
            </span>
          </div>
        )}
      </div>
    </div>
  );
}

export function IpaPortalPage() {
  const { entitlements, hasProduct } = useEntitlements();

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">IPA Portal (PIM &amp; EPIM) &amp; Reports</h1>
          <p className="text-sm text-slate-500">
            Issuing &amp; Paying Agent program allocations, transaction reports, and dealer issuance visibility
          </p>
        </div>
        <Can capability="IPA_TRANSACTION_REPORTS" action="EXPORT">
          <button
            type="button"
            className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3.5 py-2 text-sm font-medium text-white hover:bg-indigo-700"
          >
            <Download className="h-4 w-4" />
            Export Transaction Report
          </button>
        </Can>
      </div>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
        {hasProduct('IPA_PIM') && (
          <div className="rounded-xl border border-sky-200 bg-white p-5">
            <div className="text-xs font-semibold uppercase text-sky-700">NAM Program Scope</div>
            <h3 className="mt-1 text-base font-semibold text-slate-900">IPA PIM Programs</h3>
            <div className="mt-3 flex flex-wrap gap-2">
              {entitlements?.programScopes.PIM.length ? (
                entitlements.programScopes.PIM.map((id) => (
                  <span
                    key={id}
                    className="rounded-lg bg-sky-50 px-3 py-1 font-mono text-xs font-semibold text-sky-800"
                  >
                    {id}
                  </span>
                ))
              ) : (
                <span className="text-xs text-slate-500">Global internal access or no PIM programs mapped</span>
              )}
            </div>
          </div>
        )}

        {hasProduct('IPA_EPIM') && (
          <div className="rounded-xl border border-violet-200 bg-white p-5">
            <div className="text-xs font-semibold uppercase text-violet-700">EMEA Program Scope</div>
            <h3 className="mt-1 text-base font-semibold text-slate-900">IPA EPIM Programs</h3>
            <div className="mt-3 flex flex-wrap gap-2">
              {entitlements?.programScopes.EPIM.length ? (
                entitlements.programScopes.EPIM.map((id) => (
                  <span
                    key={id}
                    className="rounded-lg bg-violet-50 px-3 py-1 font-mono text-xs font-semibold text-violet-800"
                  >
                    {id}
                  </span>
                ))
              ) : (
                <span className="text-xs text-slate-500">Global internal access or no EPIM programs mapped</span>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

export function ContextAdminPage() {
  const [tab, setTab] = useState<'deals' | 'ipa'>('deals');

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-200 pb-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Context Entitlement Administration</h1>
          <p className="text-sm text-slate-500">
            Manage optional high-cardinality Deal Participant Contexts &amp; IPA PIM/EPIM Program Mappings
          </p>
        </div>

        <div className="inline-flex rounded-lg border border-slate-200 bg-white p-1 text-sm font-medium">
          <button
            type="button"
            onClick={() => setTab('deals')}
            className={`rounded-md px-3 py-1.5 ${
              tab === 'deals' ? 'bg-indigo-600 text-white' : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            Deal Access Manager
          </button>
          <button
            type="button"
            onClick={() => setTab('ipa')}
            className={`rounded-md px-3 py-1.5 ${
              tab === 'ipa' ? 'bg-indigo-600 text-white' : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            IPA Program Mapper
          </button>
        </div>
      </div>

      {tab === 'deals' ? <DealAccessManager /> : <IpaProgramMapper />}
    </div>
  );
}
