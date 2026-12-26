import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  ArrowDownUp,
  ArrowRight,
  CheckCircle2,
  Eye,
  Pencil,
  Phone,
  Plus,
  RefreshCw,
  Search,
  Tractor,
  UserCheck,
  UserMinus,
  Users,
  UserX,
  X,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { getActiveFarmers, getAllFarmers, searchFarmers } from '../api/farmerApi';
import { DeactivateFarmerDialog } from '../components/farmers/DeactivateFarmerDialog';
import { FarmerFormModal } from '../components/farmers/FarmerFormModal';
import { ReactivateFarmerDialog } from '../components/farmers/ReactivateFarmerDialog';
import { Alert } from '../components/ui/Alert';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { normalizeApiError } from '../lib/errors';
import { formatCount, formatDateOnly } from '../lib/format';
import type { Farmer } from '../types/farmer';

type StatusFilter = 'all' | 'active';
type SortKey = 'newest' | 'name' | 'code';

export default function FarmersPage() {
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [farmers, setFarmers] = useState<Farmer[]>([]);
  const [counts, setCounts] = useState<{ total: number; active: number } | null>(null);
  const [loading, setLoading] = useState(true);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [statusFilter, setStatusFilter] = useState<StatusFilter>('all');
  const [searchInput, setSearchInput] = useState('');
  const debouncedSearch = useDebouncedValue(searchInput, 250);
  const [sortBy, setSortBy] = useState<SortKey>('newest');

  const [formModalState, setFormModalState] = useState<{
    open: boolean;
    mode: 'create' | 'edit';
    farmer: Farmer | null;
  }>({ open: false, mode: 'create', farmer: null });
  const [deactivatingFarmer, setDeactivatingFarmer] = useState<Farmer | null>(null);
  const [reactivatingFarmer, setReactivatingFarmer] = useState<Farmer | null>(null);
  const [recentlyCreated, setRecentlyCreated] = useState<Farmer | null>(null);

  const abortRef = useRef<AbortController | null>(null);

  const fetchFarmers = useCallback(
    async (filter: StatusFilter, query: string, options?: { showSpinner?: boolean }) => {
      abortRef.current?.abort();
      const controller = new AbortController();
      abortRef.current = controller;

      if (options?.showSpinner) {
        setIsRefreshing(true);
      } else {
        setLoading(true);
      }
      setError(null);

      try {
        const trimmed = query.trim();
        let rows: Farmer[];

        if (trimmed) {
          const searchResult = await searchFarmers(trimmed, controller.signal);
          rows = filter === 'active' ? searchResult.filter((f) => f.active) : searchResult;
        } else if (filter === 'active') {
          rows = await getActiveFarmers(controller.signal);
        } else {
          rows = await getAllFarmers(controller.signal);
          if (!controller.signal.aborted) {
            setCounts({
              total: rows.length,
              active: rows.filter((f) => f.active).length,
            });
          }
        }

        if (!controller.signal.aborted) {
          setFarmers(rows);
        }
      } catch (err) {
        if (axios.isCancel(err) || controller.signal.aborted) return;
        setError(normalizeApiError(err).message);
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
          setIsRefreshing(false);
        }
      }
    },
    [],
  );

  useEffect(() => {
    void fetchFarmers(statusFilter, debouncedSearch);
    return () => {
      abortRef.current?.abort();
    };
  }, [statusFilter, debouncedSearch, fetchFarmers]);

  // Also ensure KPI counts stay accurate if user lands/refreshes on Active filter
  const refreshCounts = useCallback(async () => {
    try {
      const all = await getAllFarmers();
      setCounts({
        total: all.length,
        active: all.filter((f) => f.active).length,
      });
    } catch {
      // Primary list error state already handles connectivity failures
    }
  }, []);

  const sortedFarmers = useMemo(() => {
    return farmers.slice().sort((a, b) => {
      if (sortBy === 'name') {
        return a.fullName.localeCompare(b.fullName, undefined, { sensitivity: 'base' });
      }
      if (sortBy === 'code') {
        return a.farmerCode.localeCompare(b.farmerCode);
      }
      const timeA = a.createdAt ? new Date(a.createdAt).getTime() : 0;
      const timeB = b.createdAt ? new Date(b.createdAt).getTime() : 0;
      return timeB - timeA;
    });
  }, [farmers, sortBy]);

  function handleSaved(saved: Farmer, mode: 'create' | 'edit') {
    setFormModalState({ open: false, mode: 'create', farmer: null });

    if (mode === 'create') {
      setRecentlyCreated(saved);
      showToast({
        title: 'Farmer registered',
        description: `${saved.fullName} registered with code ${saved.farmerCode}.`,
        variant: 'success',
      });
    } else {
      showToast({
        title: 'Farmer updated',
        description: `${saved.fullName} (${saved.farmerCode}) details have been saved.`,
        variant: 'success',
      });
    }

    void fetchFarmers(statusFilter, debouncedSearch, { showSpinner: true });
    if (statusFilter !== 'all' || debouncedSearch.trim()) {
      void refreshCounts();
    }
  }

  function handleDeactivated() {
    setDeactivatingFarmer(null);
    void fetchFarmers(statusFilter, debouncedSearch, { showSpinner: true });
    if (statusFilter !== 'all' || debouncedSearch.trim()) {
      void refreshCounts();
    }
  }

  function handleReactivated() {
    setReactivatingFarmer(null);
    void fetchFarmers(statusFilter, debouncedSearch, { showSpinner: true });
    if (statusFilter !== 'all' || debouncedSearch.trim()) {
      void refreshCounts();
    }
  }

  const totalCount = counts?.total;
  const activeCount = counts?.active;
  const inactiveCount =
    totalCount !== undefined && activeCount !== undefined ? totalCount - activeCount : undefined;

  return (
    <div className="animate-fade-in space-y-6">
      {/* Page Header */}
      <section className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">
            Mill Operations
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink sm:text-[26px]">
            Farmers Directory
          </h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Register, search, and manage farmer profiles linked to procurement and milling.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <Button
            variant="outline"
            size="md"
            onClick={() => {
              void fetchFarmers(statusFilter, debouncedSearch, { showSpinner: true });
              if (statusFilter !== 'all' || debouncedSearch.trim()) {
                void refreshCounts();
              }
            }}
            isLoading={isRefreshing}
          >
            {!isRefreshing && <RefreshCw className="h-4 w-4" />}
            Refresh
          </Button>

          {canWrite && (
            <Button
              variant="primary"
              size="md"
              onClick={() => setFormModalState({ open: true, mode: 'create', farmer: null })}
            >
              <Plus className="h-4 w-4" />
              Register Farmer
            </Button>
          )}
        </div>
      </section>

      {/* Recently Created Farmer Banner */}
      {recentlyCreated && (
        <Alert variant="success" title="Farmer registered successfully">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>
              <strong className="font-semibold">{recentlyCreated.fullName}</strong> has been added
              with code{' '}
              <span className="rounded bg-emerald-100 px-1.5 py-0.5 font-mono text-xs font-semibold text-emerald-900">
                {recentlyCreated.farmerCode}
              </span>
              .
            </span>
            <div className="flex items-center gap-2">
              <Link
                to={`/farmers/${recentlyCreated.id}`}
                className="inline-flex items-center gap-1 rounded-lg bg-emerald-700 px-3 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-emerald-800"
              >
                Open Profile
                <ArrowRight className="h-3.5 w-3.5" />
              </Link>
              <button
                type="button"
                onClick={() => setRecentlyCreated(null)}
                className="cursor-pointer rounded-md p-1 text-emerald-700 hover:bg-emerald-100"
                aria-label="Dismiss message"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>
        </Alert>
      )}

      {/* Real-Data KPI Summary Strip */}
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <Card className="p-5">
          <div className="flex items-center justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Farmers
              </p>
              {totalCount === undefined && loading ? (
                <Skeleton className="mt-2 h-7 w-16" />
              ) : (
                <p className="tabular-nums mt-1.5 text-2xl font-bold text-ink">
                  {formatCount(totalCount)}
                </p>
              )}
            </div>
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-soft text-brand">
              <Users className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-5">
          <div className="flex items-center justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Active Farmers
              </p>
              {activeCount === undefined && loading ? (
                <Skeleton className="mt-2 h-7 w-16" />
              ) : (
                <p className="tabular-nums mt-1.5 text-2xl font-bold text-success">
                  {formatCount(activeCount)}
                </p>
              )}
            </div>
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-success-soft text-success">
              <CheckCircle2 className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-5">
          <div className="flex items-center justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Inactive Farmers
              </p>
              {inactiveCount === undefined && loading ? (
                <Skeleton className="mt-2 h-7 w-16" />
              ) : (
                <p className="tabular-nums mt-1.5 text-2xl font-bold text-ink-secondary">
                  {formatCount(inactiveCount)}
                </p>
              )}
            </div>
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-canvas text-ink-muted">
              <UserX className="h-5 w-5" />
            </div>
          </div>
        </Card>
      </section>

      {/* Main Directory Card */}
      <Card className="overflow-hidden">
        {/* Toolbar: Search, Active/All Filter, Sort */}
        <div className="flex flex-col gap-3 border-b border-line px-4 py-4 sm:px-6 lg:flex-row lg:items-center lg:justify-between">
          <div className="relative w-full lg:max-w-sm">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
            <input
              type="search"
              aria-label="Search farmers by name"
              placeholder="Search farmers by name…"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              className="block h-10 w-full rounded-lg border border-line-strong bg-white pr-9 pl-9 text-sm text-ink placeholder:text-ink-muted focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
            />
            {searchInput && (
              <button
                type="button"
                onClick={() => setSearchInput('')}
                className="absolute top-1/2 right-2.5 -translate-y-1/2 cursor-pointer rounded p-0.5 text-ink-muted hover:bg-canvas hover:text-ink"
                aria-label="Clear search"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <div
              role="group"
              aria-label="Filter farmers by status"
              className="inline-flex rounded-lg border border-line bg-canvas p-0.5"
            >
              {(
                [
                  { key: 'all', label: 'All Farmers' },
                  { key: 'active', label: 'Active Only' },
                ] as { key: StatusFilter; label: string }[]
              ).map((option) => (
                <button
                  key={option.key}
                  type="button"
                  onClick={() => setStatusFilter(option.key)}
                  className={`cursor-pointer rounded-md px-3 py-1.5 text-xs font-semibold transition-colors ${
                    statusFilter === option.key
                      ? 'bg-white text-brand-dark shadow-xs'
                      : 'text-ink-secondary hover:text-ink'
                  }`}
                >
                  {option.label}
                </button>
              ))}
            </div>

            <div className="inline-flex items-center gap-1.5">
              <ArrowDownUp className="h-3.5 w-3.5 text-ink-muted" />
              <select
                aria-label="Sort farmers"
                value={sortBy}
                onChange={(e) => setSortBy(e.target.value as SortKey)}
                className="h-9 cursor-pointer rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink-secondary focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
              >
                <option value="newest">Newest Registered</option>
                <option value="name">Name (A–Z)</option>
                <option value="code">Farmer Code</option>
              </select>
            </div>
          </div>
        </div>

        {/* Table / States */}
        {loading ? (
          <div className="space-y-3 p-5 sm:p-6">
            {Array.from({ length: 6 }).map((_, idx) => (
              <Skeleton key={idx} className="h-12 w-full" />
            ))}
          </div>
        ) : error ? (
          <ErrorState
            title="Could not load farmers"
            message={error}
            onRetry={() => void fetchFarmers(statusFilter, debouncedSearch)}
          />
        ) : sortedFarmers.length === 0 ? (
          <EmptyState
            icon={Tractor}
            title={
              searchInput.trim() || statusFilter === 'active'
                ? 'No matching farmers found'
                : 'No farmers registered yet'
            }
            description={
              searchInput.trim()
                ? `No farmers matched "${searchInput.trim()}". Try a different name or clear the search.`
                : statusFilter === 'active'
                  ? 'There are currently no active farmers. Switch to "All Farmers" or register a new farmer.'
                  : 'Get started by registering your first farmer to link procurements and milling batches.'
            }
            action={
              searchInput.trim() || statusFilter === 'active' ? (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    setSearchInput('');
                    setStatusFilter('all');
                  }}
                >
                  Clear filters
                </Button>
              ) : canWrite ? (
                <Button
                  variant="primary"
                  size="sm"
                  onClick={() => setFormModalState({ open: true, mode: 'create', farmer: null })}
                >
                  <Plus className="h-4 w-4" />
                  Register Farmer
                </Button>
              ) : undefined
            }
          />
        ) : (
          <>
            {/* Desktop Table */}
            <div className="hidden overflow-x-auto md:block">
              <table className="w-full min-w-[900px] border-collapse text-left text-sm">
                <thead>
                  <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                    <th className="px-5 py-3.5">Farmer Code</th>
                    <th className="px-4 py-3.5">Full Name</th>
                    <th className="px-4 py-3.5">Phone</th>
                    <th className="px-4 py-3.5">Village</th>
                    <th className="px-4 py-3.5">Mandal</th>
                    <th className="px-4 py-3.5">District</th>
                    <th className="px-4 py-3.5">Registered</th>
                    <th className="px-4 py-3.5">Status</th>
                    <th className="px-5 py-3.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {sortedFarmers.map((farmer) => (
                    <tr
                      key={farmer.id}
                      className="transition-colors hover:bg-surface-subtle/80"
                    >
                      <td className="px-5 py-3.5">
                        <Link
                          to={`/farmers/${farmer.id}`}
                          className="font-mono text-xs font-semibold text-brand hover:underline"
                        >
                          {farmer.farmerCode}
                        </Link>
                      </td>
                      <td className="px-4 py-3.5 font-semibold text-ink">
                        <Link to={`/farmers/${farmer.id}`} className="hover:text-brand">
                          {farmer.fullName}
                        </Link>
                      </td>
                      <td className="tabular-nums px-4 py-3.5 text-ink-secondary">
                        {farmer.phoneNumber}
                      </td>
                      <td className="px-4 py-3.5 text-ink-secondary">{farmer.village || '—'}</td>
                      <td className="px-4 py-3.5 text-ink-secondary">{farmer.mandal || '—'}</td>
                      <td className="px-4 py-3.5 text-ink-secondary">{farmer.district || '—'}</td>
                      <td className="tabular-nums px-4 py-3.5 text-xs text-ink-muted whitespace-nowrap">
                        {formatDateOnly(farmer.createdAt)}
                      </td>
                      <td className="px-4 py-3.5">
                        <Badge variant={farmer.active ? 'success' : 'neutral'}>
                          {farmer.active ? 'Active' : 'Inactive'}
                        </Badge>
                      </td>
                      <td className="px-5 py-3.5">
                        <div className="flex items-center justify-end gap-1">
                          <Link
                            to={`/farmers/${farmer.id}`}
                            className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-ink-secondary transition-colors hover:bg-brand-soft hover:text-brand-dark"
                            title="View farmer details"
                            aria-label={`View ${farmer.fullName}`}
                          >
                            <Eye className="h-4 w-4" />
                          </Link>
                          {canWrite && (
                            <>
                              <button
                                type="button"
                                onClick={() =>
                                  setFormModalState({ open: true, mode: 'edit', farmer })
                                }
                                className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-ink-secondary transition-colors hover:bg-grain-soft hover:text-[#8a5b14]"
                                title="Edit farmer"
                                aria-label={`Edit ${farmer.fullName}`}
                              >
                                <Pencil className="h-4 w-4" />
                              </button>
                              {farmer.active ? (
                                <button
                                  type="button"
                                  onClick={() => setDeactivatingFarmer(farmer)}
                                  className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-ink-secondary transition-colors hover:bg-danger-soft hover:text-danger"
                                  title="Deactivate farmer"
                                  aria-label={`Deactivate ${farmer.fullName}`}
                                >
                                  <UserMinus className="h-4 w-4" />
                                </button>
                              ) : (
                                <button
                                  type="button"
                                  onClick={() => setReactivatingFarmer(farmer)}
                                  className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-ink-secondary transition-colors hover:bg-success-soft hover:text-success"
                                  title="Reactivate farmer"
                                  aria-label={`Reactivate ${farmer.fullName}`}
                                >
                                  <UserCheck className="h-4 w-4" />
                                </button>
                              )}
                            </>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Mobile Card List */}
            <div className="divide-y divide-line md:hidden">
              {sortedFarmers.map((farmer) => (
                <div key={farmer.id} className="space-y-3 p-4">
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <Link
                        to={`/farmers/${farmer.id}`}
                        className="font-mono text-xs font-semibold text-brand"
                      >
                        {farmer.farmerCode}
                      </Link>
                      <h3 className="truncate text-sm font-bold text-ink">{farmer.fullName}</h3>
                      <p className="tabular-nums mt-0.5 inline-flex items-center gap-1.5 text-xs text-ink-secondary">
                        <Phone className="h-3.5 w-3.5 text-ink-muted" />
                        {farmer.phoneNumber}
                      </p>
                    </div>
                    <Badge variant={farmer.active ? 'success' : 'neutral'}>
                      {farmer.active ? 'Active' : 'Inactive'}
                    </Badge>
                  </div>

                  <div className="grid grid-cols-2 gap-2 rounded-xl bg-surface-subtle px-3 py-2 text-xs">
                    <div>
                      <span className="text-ink-muted">Village: </span>
                      <span className="font-medium text-ink">{farmer.village || '—'}</span>
                    </div>
                    <div>
                      <span className="text-ink-muted">District: </span>
                      <span className="font-medium text-ink">{farmer.district || '—'}</span>
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-2 pt-0.5">
                    <span className="tabular-nums text-[11px] text-ink-muted">
                      Registered {formatDateOnly(farmer.createdAt)}
                    </span>
                    <div className="flex items-center gap-1.5">
                      <Link to={`/farmers/${farmer.id}`}>
                        <Button variant="outline" size="sm">
                          <Eye className="h-3.5 w-3.5" />
                          View
                        </Button>
                      </Link>
                      {canWrite && (
                        <Button
                          variant="outline"
                          size="sm"
                          onClick={() => setFormModalState({ open: true, mode: 'edit', farmer })}
                        >
                          <Pencil className="h-3.5 w-3.5" />
                          Edit
                        </Button>
                      )}
                      {canWrite && farmer.active && (
                        <Button
                          variant="ghost"
                          size="sm"
                          className="text-danger hover:bg-danger-soft hover:text-danger"
                          onClick={() => setDeactivatingFarmer(farmer)}
                          title="Deactivate farmer"
                        >
                          <UserMinus className="h-3.5 w-3.5" />
                        </Button>
                      )}
                      {canWrite && !farmer.active && (
                        <Button
                          variant="outline"
                          size="sm"
                          className="border-emerald-200 text-success hover:bg-success-soft"
                          onClick={() => setReactivatingFarmer(farmer)}
                          title="Reactivate farmer"
                        >
                          <UserCheck className="h-3.5 w-3.5" />
                          Reactivate
                        </Button>
                      )}
                    </div>
                  </div>
                </div>
              ))}
            </div>

            {/* Table Footer */}
            <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line bg-surface-subtle px-5 py-3 text-xs text-ink-muted sm:px-6">
              <span>
                Showing <strong className="text-ink">{sortedFarmers.length}</strong>{' '}
                {sortedFarmers.length === 1 ? 'farmer' : 'farmers'}
                {debouncedSearch.trim() ? ` matching "${debouncedSearch.trim()}"` : ''}
                {statusFilter === 'active' ? ' (active only)' : ''}
              </span>
              {!canWrite && <span>Read-only access for your role</span>}
            </div>
          </>
        )}
      </Card>

      {/* Modals */}
      <FarmerFormModal
        open={formModalState.open}
        mode={formModalState.mode}
        initialFarmer={formModalState.farmer}
        onClose={() => setFormModalState({ open: false, mode: 'create', farmer: null })}
        onSaved={handleSaved}
      />

      <DeactivateFarmerDialog
        farmer={deactivatingFarmer}
        onClose={() => setDeactivatingFarmer(null)}
        onDeactivated={handleDeactivated}
      />

      <ReactivateFarmerDialog
        farmer={reactivatingFarmer}
        onClose={() => setReactivatingFarmer(null)}
        onReactivated={handleReactivated}
      />
    </div>
  );
}
