import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Clock, Plus, Search, Trash2, Users } from 'lucide-react';
import {
  assignDealParticipant,
  revokeDealParticipant,
  searchDeals,
} from '../api/client';
import { Can } from '../authz/Can';
import type { DealParticipant } from '../types/entitlements';

const PRODUCT_OPTIONS = [
  'DELAYED_DRAW_TL',
  'SYNDICATED_LOAN',
  'BILATERAL_CLUB_LOAN',
  'ESCROW_MA',
  'ESCROW_COMMERCIAL',
  'BOND_CORP_HIGH_GRADE',
  'BOND_HIGH_YIELD',
  'CLO_CDO',
  'ABS_MBS',
  'COLLATERAL_SECURITY_AGENT',
];

function computeExpiryBadge(row: DealParticipant): {
  label: string;
  className: string;
} {
  if (row.revokedAt) {
    return {
      label: 'Revoked',
      className: 'bg-slate-200 text-slate-700',
    };
  }
  if (!row.expiresAt) {
    return {
      label: 'No Expiry',
      className: 'bg-emerald-50 text-emerald-700 border border-emerald-200',
    };
  }
  const diffMs = new Date(row.expiresAt).getTime() - Date.now();
  const daysLeft = Math.ceil(diffMs / (1000 * 60 * 60 * 24));
  if (daysLeft <= 0) {
    return {
      label: `Expired (${Math.abs(daysLeft)}d ago)`,
      className: 'bg-rose-50 text-rose-700 border border-rose-200',
    };
  }
  if (daysLeft <= 21) {
    return {
      label: `Expiring Soon (${daysLeft}d left)`,
      className: 'bg-amber-50 text-amber-700 border border-amber-200',
    };
  }
  return {
    label: `Active (${daysLeft}d left)`,
    className: 'bg-emerald-50 text-emerald-700 border border-emerald-200',
  };
}

export function DealAccessManager() {
  const [rows, setRows] = useState<DealParticipant[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [filterDealId, setFilterDealId] = useState('');
  const [filterProduct, setFilterProduct] = useState('');
  const [filterOrgId, setFilterOrgId] = useState('');

  const [dealId, setDealId] = useState('DEAL_10045');
  const [productCode, setProductCode] = useState('DELAYED_DRAW_TL');
  const [region, setRegion] = useState('NAM');
  const [principalId, setPrincipalId] = useState('');
  const [orgId, setOrgId] = useState('');
  const [dealRole, setDealRole] = useState('EXT_DEAL_COUNSEL');
  const [dealLifecycle, setDealLifecycle] = useState('NEGOTIATION');
  const [submitting, setSubmitting] = useState(false);

  const loadRows = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await searchDeals({
        dealId: filterDealId || undefined,
        productCode: filterProduct || undefined,
        orgId: filterOrgId || undefined,
      });
      setRows(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load deal participants');
    } finally {
      setLoading(false);
    }
  }, [filterDealId, filterProduct, filterOrgId]);

  useEffect(() => {
    void loadRows();
  }, [loadRows]);

  async function handleAssign(e: FormEvent) {
    e.preventDefault();
    if (!dealId.trim() || !principalId.trim() || !orgId.trim()) return;
    setSubmitting(true);
    setError(null);
    try {
      await assignDealParticipant(dealId.trim(), {
        productCode,
        region,
        principalId: principalId.trim(),
        orgId: orgId.trim(),
        dealRole: dealRole.trim(),
        dealLifecycle: dealLifecycle.trim(),
      });
      setPrincipalId('');
      await loadRows();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to assign participant');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleRevoke(row: DealParticipant) {
    setError(null);
    try {
      await revokeDealParticipant(row.dealId, row.id);
      await loadRows();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to revoke assignment');
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="flex items-center gap-2 text-lg font-semibold text-slate-900">
            <Users className="h-5 w-5 text-indigo-600" />
            Deal Participant Context (6-Month TTL)
          </h2>
          <p className="mt-0.5 text-sm text-slate-500">
            Assign or revoke external counsel and client deal scopes. New assignments default to a 6-month TTL.
          </p>
        </div>
      </div>

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      <Can capability="CONTEXT_ADMIN" action="CREATE">
        <form
          onSubmit={handleAssign}
          className="grid grid-cols-1 gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-xs md:grid-cols-4"
        >
          <div>
            <label className="block text-xs font-medium text-slate-600">Deal ID</label>
            <input
              value={dealId}
              onChange={(e) => setDealId(e.target.value)}
              placeholder="DEAL_10045"
              required
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">Product Code</label>
            <select
              value={productCode}
              onChange={(e) => setProductCode(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            >
              {PRODUCT_OPTIONS.map((p) => (
                <option key={p} value={p}>
                  {p}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">Region</label>
            <select
              value={region}
              onChange={(e) => setRegion(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            >
              <option value="NAM">NAM</option>
              <option value="EMEA">EMEA</option>
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">Principal ID</label>
            <input
              value={principalId}
              onChange={(e) => setPrincipalId(e.target.value)}
              placeholder="usr_ext_78421"
              required
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">Org ID</label>
            <input
              value={orgId}
              onChange={(e) => setOrgId(e.target.value)}
              placeholder="ORG_LAW_402"
              required
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">Deal Role</label>
            <input
              value={dealRole}
              onChange={(e) => setDealRole(e.target.value)}
              required
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">Lifecycle</label>
            <select
              value={dealLifecycle}
              onChange={(e) => setDealLifecycle(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            >
              <option value="ORIGINATION">ORIGINATION</option>
              <option value="NEGOTIATION">NEGOTIATION</option>
              <option value="CLOSING">CLOSING</option>
            </select>
          </div>
          <div className="flex items-end">
            <button
              type="submit"
              disabled={submitting}
              className="inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              <Plus className="h-4 w-4" />
              {submitting ? 'Assigning...' : 'Assign (+6 Mo TTL)'}
            </button>
          </div>
        </form>
      </Can>

      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-slate-200 bg-white p-3">
        <Search className="h-4 w-4 text-slate-400" />
        <input
          value={filterDealId}
          onChange={(e) => setFilterDealId(e.target.value)}
          placeholder="Filter Deal ID..."
          className="rounded-md border border-slate-300 px-2.5 py-1 text-sm"
        />
        <input
          value={filterProduct}
          onChange={(e) => setFilterProduct(e.target.value)}
          placeholder="Filter Product..."
          className="rounded-md border border-slate-300 px-2.5 py-1 text-sm"
        />
        <input
          value={filterOrgId}
          onChange={(e) => setFilterOrgId(e.target.value)}
          placeholder="Filter Org ID..."
          className="rounded-md border border-slate-300 px-2.5 py-1 text-sm"
        />
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xs">
        <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
          <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
            <tr>
              <th className="px-4 py-3">Deal / Product</th>
              <th className="px-4 py-3">Principal / Org</th>
              <th className="px-4 py-3">Role / Lifecycle</th>
              <th className="px-4 py-3">Region</th>
              <th className="px-4 py-3">6-Month TTL Status</th>
              <th className="px-4 py-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {loading ? (
              <tr>
                <td colSpan={6} className="px-4 py-8 text-center text-slate-500">
                  Loading deal assignments...
                </td>
              </tr>
            ) : rows.length === 0 ? (
              <tr>
                <td colSpan={6} className="px-4 py-8 text-center text-slate-500">
                  No deal participant mappings match the current filters.
                </td>
              </tr>
            ) : (
              rows.map((row) => {
                const badge = computeExpiryBadge(row);
                return (
                  <tr key={row.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <div className="font-mono font-semibold text-slate-900">{row.dealId}</div>
                      <div className="text-xs text-slate-500">{row.productCode}</div>
                    </td>
                    <td className="px-4 py-3">
                      <div className="font-mono text-slate-800">{row.principalId}</div>
                      <div className="text-xs text-slate-500">{row.orgId}</div>
                    </td>
                    <td className="px-4 py-3">
                      <div className="text-slate-800">{row.dealRole}</div>
                      <div className="text-xs text-slate-500">{row.dealLifecycle}</div>
                    </td>
                    <td className="px-4 py-3 font-mono text-xs">{row.region}</td>
                    <td className="px-4 py-3">
                      <span
                        className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-medium ${badge.className}`}
                      >
                        <Clock className="h-3 w-3" />
                        {badge.label}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right">
                      {!row.revokedAt && (
                        <Can capability="CONTEXT_ADMIN" action="DELETE">
                          <button
                            type="button"
                            onClick={() => void handleRevoke(row)}
                            className="inline-flex items-center gap-1 rounded-md border border-rose-200 px-2.5 py-1 text-xs font-medium text-rose-700 hover:bg-rose-50"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                            Revoke
                          </button>
                        </Can>
                      )}
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
