import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Globe2, Plus, Trash2 } from 'lucide-react';
import {
  createIpaProgram,
  listIpaPrograms,
  revokeIpaProgram,
} from '../api/client';
import { Can } from '../authz/Can';
import type { IpaProgramMapping } from '../types/entitlements';

export function IpaProgramMapper() {
  const [rows, setRows] = useState<IpaProgramMapping[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [programTypeFilter, setProgramTypeFilter] = useState<'ALL' | 'PIM' | 'EPIM'>('ALL');
  const [regionFilter, setRegionFilter] = useState<'ALL' | 'NAM' | 'EMEA'>('ALL');

  const [programId, setProgramId] = useState('PIM_2026_05');
  const [programType, setProgramType] = useState<'PIM' | 'EPIM'>('PIM');
  const [participantOrgId, setParticipantOrgId] = useState('ORG_DEALER_901');
  const [principalId, setPrincipalId] = useState('');
  const [region, setRegion] = useState('NAM');
  const [submitting, setSubmitting] = useState(false);

  const loadRows = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await listIpaPrograms({
        programType: programTypeFilter === 'ALL' ? undefined : programTypeFilter,
        region: regionFilter === 'ALL' ? undefined : regionFilter,
      });
      setRows(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load IPA program mappings');
    } finally {
      setLoading(false);
    }
  }, [programTypeFilter, regionFilter]);

  useEffect(() => {
    void loadRows();
  }, [loadRows]);

  async function handleCreate(e: FormEvent) {
    e.preventDefault();
    if (!programId.trim() || !participantOrgId.trim()) return;
    setSubmitting(true);
    setError(null);
    try {
      const validUntil = new Date(Date.now() + 365 * 24 * 60 * 60 * 1000).toISOString();
      await createIpaProgram({
        programId: programId.trim(),
        programType,
        participantOrgId: participantOrgId.trim(),
        principalId: principalId.trim() || null,
        region,
        validUntil,
      });
      setPrincipalId('');
      await loadRows();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create IPA program mapping');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleRevoke(id: string) {
    setError(null);
    try {
      await revokeIpaProgram(id);
      await loadRows();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to revoke program mapping');
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="flex items-center gap-2 text-lg font-semibold text-slate-900">
            <Globe2 className="h-5 w-5 text-indigo-600" />
            IPA PIM &amp; EPIM Program Mapper
          </h2>
          <p className="mt-0.5 text-sm text-slate-500">
            Map issuing clients and dealers to authorized Money Market / Commercial Paper PIM and EPIM programs by region.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <div className="inline-flex rounded-lg border border-slate-200 bg-white p-1 text-xs font-medium">
            {(['ALL', 'PIM', 'EPIM'] as const).map((type) => (
              <button
                key={type}
                type="button"
                onClick={() => setProgramTypeFilter(type)}
                className={`rounded-md px-2.5 py-1 ${
                  programTypeFilter === type
                    ? 'bg-indigo-600 text-white'
                    : 'text-slate-600 hover:bg-slate-100'
                }`}
              >
                {type}
              </button>
            ))}
          </div>

          <div className="inline-flex rounded-lg border border-slate-200 bg-white p-1 text-xs font-medium">
            {(['ALL', 'NAM', 'EMEA'] as const).map((reg) => (
              <button
                key={reg}
                type="button"
                onClick={() => setRegionFilter(reg)}
                className={`rounded-md px-2.5 py-1 ${
                  regionFilter === reg
                    ? 'bg-slate-900 text-white'
                    : 'text-slate-600 hover:bg-slate-100'
                }`}
              >
                {reg}
              </button>
            ))}
          </div>
        </div>
      </div>

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      <Can capability="CONTEXT_ADMIN" action="CREATE">
        <form
          onSubmit={handleCreate}
          className="grid grid-cols-1 gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-xs md:grid-cols-6"
        >
          <div>
            <label className="block text-xs font-medium text-slate-600">Program ID</label>
            <input
              value={programId}
              onChange={(e) => setProgramId(e.target.value)}
              required
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">Program Type</label>
            <select
              value={programType}
              onChange={(e) => setProgramType(e.target.value as 'PIM' | 'EPIM')}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            >
              <option value="PIM">PIM (NAM)</option>
              <option value="EPIM">EPIM (EMEA)</option>
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">Participant Org ID</label>
            <input
              value={participantOrgId}
              onChange={(e) => setParticipantOrgId(e.target.value)}
              required
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">Principal ID (optional)</label>
            <input
              value={principalId}
              onChange={(e) => setPrincipalId(e.target.value)}
              placeholder="Leave blank for org-wide"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            />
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
          <div className="flex items-end">
            <button
              type="submit"
              disabled={submitting}
              className="inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              <Plus className="h-4 w-4" />
              {submitting ? 'Saving...' : 'Map Program'}
            </button>
          </div>
        </form>
      </Can>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xs">
        <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
          <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
            <tr>
              <th className="px-4 py-3">Program ID</th>
              <th className="px-4 py-3">Type</th>
              <th className="px-4 py-3">Participant Org</th>
              <th className="px-4 py-3">Principal Scope</th>
              <th className="px-4 py-3">Region</th>
              <th className="px-4 py-3">Status</th>
              <th className="px-4 py-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {loading ? (
              <tr>
                <td colSpan={7} className="px-4 py-8 text-center text-slate-500">
                  Loading IPA program mappings...
                </td>
              </tr>
            ) : rows.length === 0 ? (
              <tr>
                <td colSpan={7} className="px-4 py-8 text-center text-slate-500">
                  No IPA program mappings found.
                </td>
              </tr>
            ) : (
              rows.map((row) => {
                const isExpired = row.validUntil ? new Date(row.validUntil).getTime() <= Date.now() : false;
                return (
                  <tr key={row.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3 font-mono font-semibold text-slate-900">
                      {row.programId}
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`rounded-md px-2 py-0.5 text-xs font-semibold ${
                          row.programType === 'EPIM'
                            ? 'bg-violet-50 text-violet-700'
                            : 'bg-sky-50 text-sky-700'
                        }`}
                      >
                        {row.programType}
                      </span>
                    </td>
                    <td className="px-4 py-3 font-mono text-xs">{row.participantOrgId}</td>
                    <td className="px-4 py-3 font-mono text-xs text-slate-600">
                      {row.principalId || 'ALL ORG USERS'}
                    </td>
                    <td className="px-4 py-3 font-mono text-xs">{row.region}</td>
                    <td className="px-4 py-3">
                      {row.revokedAt ? (
                        <span className="rounded-full bg-slate-200 px-2.5 py-0.5 text-xs text-slate-700">
                          Revoked
                        </span>
                      ) : isExpired ? (
                        <span className="rounded-full bg-rose-50 px-2.5 py-0.5 text-xs text-rose-700">
                          Expired
                        </span>
                      ) : (
                        <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs text-emerald-700">
                          Active
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right">
                      {!row.revokedAt && (
                        <Can capability="CONTEXT_ADMIN" action="DELETE">
                          <button
                            type="button"
                            onClick={() => void handleRevoke(row.id)}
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
