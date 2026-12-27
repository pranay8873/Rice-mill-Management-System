import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  ArrowDownUp,
  ChevronLeft,
  ChevronRight,
  Cog,
  Eye,
  Gauge,
  PackageCheck,
  Pencil,
  Plus,
  RefreshCw,
  Scale,
  Search,
  Trash2,
  Wheat,
  X,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { getDashboardMilling } from '../api/dashboardApi';
import { getActiveFarmers, getAllFarmers } from '../api/farmerApi';
import {
  getAllMillingBatches,
  getMillingBatchesByDateRange,
  getMillingBatchesByFarmer,
  searchMillingBatchesByFarmer,
} from '../api/millingApi';
import { DeactivateMillingDialog } from '../components/milling/DeactivateMillingDialog';
import { MillingTypeBadge, OwnershipTypeBadge } from '../components/milling/MillingBadges';
import { MillingBatchFormModal } from '../components/milling/MillingBatchFormModal';
import { PostMillingOutputDialog } from '../components/milling/PostMillingOutputDialog';
import { PaymentStatusBadge } from '../components/procurements/PaymentStatusBadge';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { normalizeApiError } from '../lib/errors';
import {
  formatCount,
  formatCurrency,
  formatDateOnly,
  formatPercent,
  formatWeight,
} from '../lib/format';
import type { DashboardMillingDTO } from '../types/dashboard';
import type { Farmer } from '../types/farmer';
import type { MillingBatch, MillingType } from '../types/milling';
import type { PaymentStatus } from '../types/procurement';

type TypeFilter = 'ALL' | MillingType;
type PayFilter = 'ALL' | PaymentStatus;
type SortKey =
  | 'date_desc'
  | 'date_asc'
  | 'code_desc'
  | 'farmer_asc'
  | 'input_desc'
  | 'output_desc';

const PAGE_SIZES = [10, 25, 50] as const;

export default function MillingPage() {
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [batches, setBatches] = useState<MillingBatch[]>([]);
  const [dashboardStats, setDashboardStats] = useState<DashboardMillingDTO | null>(null);
  const [allFarmers, setAllFarmers] = useState<Farmer[]>([]);
  const [activeFarmers, setActiveFarmers] = useState<Farmer[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Filters
  const [searchInput, setSearchInput] = useState('');
  const debouncedSearch = useDebouncedValue(searchInput, 250);
  const [farmerFilter, setFarmerFilter] = useState('ALL');
  const [typeFilter, setTypeFilter] = useState<TypeFilter>('ALL');
  const [paymentFilter, setPaymentFilter] = useState<PayFilter>('ALL');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [dateError, setDateError] = useState<string | null>(null);

  // Sort & Pagination
  const [sortBy, setSortBy] = useState<SortKey>('date_desc');
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState<number>(10);

  // Dialogs
  const [formModal, setFormModal] = useState<{
    open: boolean;
    mode: 'create' | 'edit';
    batch: MillingBatch | null;
  }>({ open: false, mode: 'create', batch: null });
  const [postTarget, setPostTarget] = useState<MillingBatch | null>(null);
  const [deactivateTarget, setDeactivateTarget] = useState<MillingBatch | null>(null);
  const [recentlySaved, setRecentlySaved] = useState<MillingBatch | null>(null);

  const abortRef = useRef<AbortController | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([getAllFarmers(controller.signal), getActiveFarmers(controller.signal)])
      .then(([all, active]) => {
        if (controller.signal.aborted) return;
        setAllFarmers(all);
        setActiveFarmers(active);
      })
      .catch(() => {
        // Non-blocking: batch list still loads
      });
    return () => controller.abort();
  }, []);

  const fetchBatchesAndStats = useCallback(
    async (options?: { showSpinner?: boolean }) => {
      if (startDate && endDate && startDate > endDate) {
        setDateError('Start date cannot be after end date.');
        return;
      }
      setDateError(null);

      abortRef.current?.abort();
      const controller = new AbortController();
      abortRef.current = controller;

      if (options?.showSpinner) setRefreshing(true);
      else setLoading(true);
      setError(null);

      try {
        const trimmedSearch = debouncedSearch.trim();
        const looksLikeCode = /^(mill|proc)-/i.test(trimmedSearch);
        const hasDateRange = Boolean(startDate && endDate);
        const dateParams =
          startDate || endDate
            ? {
                ...(startDate ? { startDate } : {}),
                ...(endDate ? { endDate } : {}),
              }
            : undefined;

        let listPromise: Promise<MillingBatch[]>;
        if (farmerFilter !== 'ALL') {
          listPromise = getMillingBatchesByFarmer(farmerFilter, controller.signal);
        } else if (hasDateRange) {
          listPromise = getMillingBatchesByDateRange(startDate, endDate, controller.signal);
        } else if (trimmedSearch && !looksLikeCode) {
          listPromise = searchMillingBatchesByFarmer(trimmedSearch, controller.signal);
        } else {
          listPromise = getAllMillingBatches(controller.signal);
        }

        const [rows, stats] = await Promise.all([
          listPromise,
          getDashboardMilling(dateParams, controller.signal),
        ]);

        if (!controller.signal.aborted) {
          setBatches(rows);
          setDashboardStats(stats);
          setPage(1);
        }
      } catch (err) {
        if (axios.isCancel(err) || controller.signal.aborted) return;
        setError(normalizeApiError(err).message);
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    },
    [debouncedSearch, farmerFilter, startDate, endDate],
  );

  useEffect(() => {
    void fetchBatchesAndStats();
    return () => abortRef.current?.abort();
  }, [fetchBatchesAndStats]);

  const filteredAndSorted = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase();

    const filtered = batches.filter((b) => {
      if (typeFilter !== 'ALL' && b.millingType !== typeFilter) return false;
      if (paymentFilter !== 'ALL' && b.paymentStatus !== paymentFilter) return false;
      if (startDate && b.millingDate < startDate) return false;
      if (endDate && b.millingDate > endDate) return false;
      if (q) {
        const matchCode = b.batchCode.toLowerCase().includes(q);
        const matchFarmer = b.farmerName.toLowerCase().includes(q);
        const matchVariety = b.paddyVariety.toLowerCase().includes(q);
        const matchProc = b.procurementCode?.toLowerCase().includes(q) ?? false;
        if (!matchCode && !matchFarmer && !matchVariety && !matchProc) return false;
      }
      return true;
    });

    return [...filtered].sort((a, b) => {
      switch (sortBy) {
        case 'date_asc':
          return a.millingDate.localeCompare(b.millingDate) || a.id - b.id;
        case 'code_desc':
          return b.batchCode.localeCompare(a.batchCode);
        case 'farmer_asc':
          return a.farmerName.localeCompare(b.farmerName);
        case 'input_desc':
          return b.inputPaddyWeight - a.inputPaddyWeight;
        case 'output_desc':
          return b.totalOutputWeight - a.totalOutputWeight;
        case 'date_desc':
        default:
          return b.millingDate.localeCompare(a.millingDate) || b.id - a.id;
      }
    });
  }, [batches, typeFilter, paymentFilter, startDate, endDate, debouncedSearch, sortBy]);

  const breakdown = useMemo(() => {
    let direct = 0;
    let custom = 0;
    let totalLoss = 0;
    for (const b of batches) {
      if (b.millingType === 'DIRECT_PROCUREMENT') direct += 1;
      else custom += 1;
      totalLoss += Number(b.processingLossWeight || 0);
    }
    return { direct, custom, total: batches.length, totalLoss };
  }, [batches]);

  const totalPages = Math.max(1, Math.ceil(filteredAndSorted.length / pageSize));
  const safePage = Math.min(page, totalPages);
  const paginatedRows = useMemo(() => {
    const start = (safePage - 1) * pageSize;
    return filteredAndSorted.slice(start, start + pageSize);
  }, [filteredAndSorted, safePage, pageSize]);

  const hasActiveFilters = Boolean(
    searchInput.trim() ||
      farmerFilter !== 'ALL' ||
      typeFilter !== 'ALL' ||
      paymentFilter !== 'ALL' ||
      startDate ||
      endDate,
  );

  function clearFilters() {
    setSearchInput('');
    setFarmerFilter('ALL');
    setTypeFilter('ALL');
    setPaymentFilter('ALL');
    setStartDate('');
    setEndDate('');
    setDateError(null);
    setPage(1);
  }

  function handleSaved(saved: MillingBatch, mode: 'create' | 'edit') {
    setFormModal({ open: false, mode: 'create', batch: null });
    setRecentlySaved(saved);
    showToast({
      title: mode === 'create' ? 'Milling batch created' : 'Milling batch updated',
      description: `${saved.batchCode} · Input ${formatWeight(saved.inputPaddyWeight)} → Output ${formatWeight(saved.totalOutputWeight)}`,
      variant: 'success',
    });
    void fetchBatchesAndStats({ showSpinner: true });
  }

  function handleDeactivated(updated: MillingBatch) {
    setDeactivateTarget(null);
    showToast({
      title: 'Milling batch deactivated',
      description: `${updated.batchCode} removed from active list.`,
      variant: 'info',
    });
    void fetchBatchesAndStats({ showSpinner: true });
  }

  const directPct = breakdown.total > 0 ? (breakdown.direct / breakdown.total) * 100 : 0;
  const customPct = breakdown.total > 0 ? (breakdown.custom / breakdown.total) * 100 : 0;

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">
            Mill Operations
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink">Milling Batches</h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Track direct procurement and custom milling operations, yields, by-products, and losses.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <Button
            variant="outline"
            size="sm"
            onClick={() => void fetchBatchesAndStats({ showSpinner: true })}
            isLoading={refreshing}
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && (
            <Button
              variant="primary"
              size="sm"
              onClick={() => setFormModal({ open: true, mode: 'create', batch: null })}
            >
              <Plus className="h-4 w-4" />
              New Milling Batch
            </Button>
          )}
        </div>
      </div>

      {/* KPI Dashboard backed by GET /api/v1/dashboard/milling */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Batches
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-20" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCount(dashboardStats?.totalOperations)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                {startDate || endDate ? 'Within selected date filter' : 'Active milling batches'}
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-brand-soft text-brand">
              <Cog className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Paddy Processed
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatWeight(dashboardStats?.totalPaddyProcessed)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Total input paddy weight</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-grain-soft text-[#8a5b14]">
              <Wheat className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Rice Output
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatWeight(dashboardStats?.totalRiceOutput)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Head rice + broken rice</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-emerald-200 bg-success-soft text-success">
              <Scale className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                By-Product Output
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatWeight(dashboardStats?.totalByProductOutput)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Rice bran + rice husk</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-info-soft text-info">
              <PackageCheck className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Milling Efficiency
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-24" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-brand">
                  {formatPercent(dashboardStats?.millingEfficiency)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                Loaded loss total: {formatWeight(breakdown.totalLoss)}
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-brand-soft text-brand">
              <Gauge className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
            Batch Type Breakdown
          </p>
          {loading && batches.length === 0 ? (
            <Skeleton className="mt-3 h-10 w-full" />
          ) : (
            <div className="mt-2.5 space-y-2.5">
              <div className="flex h-2.5 w-full overflow-hidden rounded-full bg-canvas">
                {directPct > 0 && (
                  <div
                    className="bg-brand transition-all"
                    style={{ width: `${directPct}%` }}
                    title={`Direct Procurement: ${breakdown.direct}`}
                  />
                )}
                {customPct > 0 && (
                  <div
                    className="bg-amber-500 transition-all"
                    style={{ width: `${customPct}%` }}
                    title={`Custom Milling: ${breakdown.custom}`}
                  />
                )}
              </div>
              <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                <span className="inline-flex items-center gap-1.5 text-ink-secondary">
                  <span className="h-2 w-2 rounded-full bg-brand" />
                  Direct (Mill):{' '}
                  <strong className="tabular-nums text-ink">{breakdown.direct}</strong>
                </span>
                <span className="inline-flex items-center gap-1.5 text-ink-secondary">
                  <span className="h-2 w-2 rounded-full bg-amber-500" />
                  Custom (Farmer):{' '}
                  <strong className="tabular-nums text-ink">{breakdown.custom}</strong>
                </span>
              </div>
            </div>
          )}
        </Card>
      </div>

      {recentlySaved && (
        <Alert variant="success" title={`Saved ${recentlySaved.batchCode}`}>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>
              {recentlySaved.farmerName} · Input {formatWeight(recentlySaved.inputPaddyWeight)} →
              Output {formatWeight(recentlySaved.totalOutputWeight)} · Loss{' '}
              {formatWeight(recentlySaved.processingLossWeight)}
            </span>
            <div className="flex items-center gap-3">
              <Link
                to={`/milling/${recentlySaved.id}`}
                className="text-xs font-semibold text-brand hover:underline"
              >
                View batch
              </Link>
              <button
                type="button"
                onClick={() => setRecentlySaved(null)}
                className="cursor-pointer rounded p-0.5 text-ink-muted hover:text-ink"
                aria-label="Dismiss"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        </Alert>
      )}

      {/* Search & Filters */}
      <Card className="p-4 sm:p-5">
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-6">
          <div className="relative md:col-span-2">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
            <input
              type="search"
              value={searchInput}
              onChange={(e) => {
                setSearchInput(e.target.value);
                setPage(1);
              }}
              placeholder="Search batch code, procurement code, farmer, or variety…"
              className="h-10 w-full rounded-lg border border-line-strong bg-white pr-3 pl-9.5 text-sm text-ink placeholder:text-ink-muted/75 focus:border-brand focus:ring-2 focus:ring-brand/15 focus:outline-none"
            />
          </div>

          <select
            value={farmerFilter}
            onChange={(e) => {
              setFarmerFilter(e.target.value);
              setPage(1);
            }}
            aria-label="Filter by farmer"
            className="h-10 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:ring-2 focus:ring-brand/15 focus:outline-none"
          >
            <option value="ALL">All Farmers</option>
            {allFarmers.map((f) => (
              <option key={f.id} value={String(f.id)}>
                {f.fullName} ({f.farmerCode}){f.active ? '' : ' · Inactive'}
              </option>
            ))}
          </select>

          <select
            value={typeFilter}
            onChange={(e) => {
              setTypeFilter(e.target.value as TypeFilter);
              setPage(1);
            }}
            aria-label="Filter by milling type"
            className="h-10 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:ring-2 focus:ring-brand/15 focus:outline-none"
          >
            <option value="ALL">All Types</option>
            <option value="DIRECT_PROCUREMENT">Direct Procurement</option>
            <option value="CUSTOM_MILLING">Custom Milling</option>
          </select>

          <input
            type="date"
            value={startDate}
            onChange={(e) => {
              setStartDate(e.target.value);
              setPage(1);
            }}
            aria-label="Start date"
            className="h-10 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:ring-2 focus:ring-brand/15 focus:outline-none"
          />

          <input
            type="date"
            value={endDate}
            onChange={(e) => {
              setEndDate(e.target.value);
              setPage(1);
            }}
            aria-label="End date"
            className="h-10 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:ring-2 focus:ring-brand/15 focus:outline-none"
          />
        </div>

        {dateError && <p className="mt-2 text-xs font-medium text-danger">{dateError}</p>}

        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-line pt-3">
          <div className="flex flex-wrap items-center gap-3 text-xs text-ink-muted">
            <span>
              Showing <strong className="tabular-nums text-ink">{filteredAndSorted.length}</strong>{' '}
              batch{filteredAndSorted.length === 1 ? '' : 'es'}
            </span>
            <select
              value={paymentFilter}
              onChange={(e) => {
                setPaymentFilter(e.target.value as PayFilter);
                setPage(1);
              }}
              aria-label="Filter by payment status"
              className="h-8 rounded-lg border border-line-strong bg-white px-2 text-xs font-medium text-ink focus:border-brand focus:outline-none"
            >
              <option value="ALL">All Fee Statuses</option>
              <option value="UNPAID">Unpaid</option>
              <option value="PARTIALLY_PAID">Partially Paid</option>
              <option value="PAID">Paid</option>
            </select>
            {hasActiveFilters && (
              <button
                type="button"
                onClick={clearFilters}
                className="inline-flex cursor-pointer items-center gap-1 rounded-md px-2 py-0.5 font-semibold text-brand hover:bg-brand-soft"
              >
                <X className="h-3 w-3" />
                Clear filters
              </button>
            )}
          </div>

          <div className="flex items-center gap-2">
            <ArrowDownUp className="h-3.5 w-3.5 text-ink-muted" />
            <select
              value={sortBy}
              onChange={(e) => setSortBy(e.target.value as SortKey)}
              aria-label="Sort milling batches"
              className="h-8 rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink focus:border-brand focus:outline-none"
            >
              <option value="date_desc">Date: Newest first</option>
              <option value="date_asc">Date: Oldest first</option>
              <option value="code_desc">Code: Z–A</option>
              <option value="farmer_asc">Farmer: A–Z</option>
              <option value="input_desc">Input Paddy: High–Low</option>
              <option value="output_desc">Total Output: High–Low</option>
            </select>
          </div>
        </div>
      </Card>

      {/* Listing */}
      <Card className="overflow-hidden">
        {loading ? (
          <div className="space-y-3 p-6">
            {Array.from({ length: 5 }).map((_, i) => (
              <Skeleton key={i} className="h-12 w-full" />
            ))}
          </div>
        ) : error ? (
          <div className="p-6">
            <ErrorState
              title="Unable to load milling batches"
              message={error}
              onRetry={() => void fetchBatchesAndStats()}
            />
          </div>
        ) : paginatedRows.length === 0 ? (
          <div className="p-8">
            <EmptyState
              icon={Cog}
              title={hasActiveFilters ? 'No matching milling batches' : 'No milling batches yet'}
              description={
                hasActiveFilters
                  ? 'Try adjusting your search query, farmer filter, milling type, or date range.'
                  : 'Create a direct procurement or custom milling batch to start tracking output yields and losses.'
              }
              action={
                hasActiveFilters ? (
                  <Button variant="outline" size="sm" onClick={clearFilters}>
                    Clear Filters
                  </Button>
                ) : canWrite ? (
                  <Button
                    variant="primary"
                    size="sm"
                    onClick={() => setFormModal({ open: true, mode: 'create', batch: null })}
                  >
                    <Plus className="h-4 w-4" />
                    New Milling Batch
                  </Button>
                ) : undefined
              }
            />
          </div>
        ) : (
          <>
            {/* Desktop table */}
            <div className="hidden overflow-x-auto lg:block">
              <table className="w-full min-w-[980px] text-left text-sm">
                <thead>
                  <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                    <th className="px-5 py-3.5">Batch</th>
                    <th className="px-4 py-3.5">Type / Ownership</th>
                    <th className="px-4 py-3.5">Farmer / Source</th>
                    <th className="px-4 py-3.5">Date</th>
                    <th className="px-4 py-3.5 text-right">Input</th>
                    <th className="px-4 py-3.5 text-right">Output</th>
                    <th className="px-4 py-3.5 text-right">Loss</th>
                    <th className="px-4 py-3.5 text-right">Charge</th>
                    <th className="px-4 py-3.5">Fee Status</th>
                    <th className="px-5 py-3.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {paginatedRows.map((b) => (
                    <tr key={b.id} className="transition-colors hover:bg-surface-subtle/70">
                      <td className="px-5 py-3.5">
                        <Link
                          to={`/milling/${b.id}`}
                          className="font-mono text-xs font-semibold text-brand hover:underline"
                        >
                          {b.batchCode}
                        </Link>
                        <p className="text-[11px] text-ink-muted">{b.paddyVariety}</p>
                      </td>
                      <td className="px-4 py-3.5">
                        <div className="flex flex-col items-start gap-1">
                          <MillingTypeBadge type={b.millingType} />
                          <OwnershipTypeBadge ownership={b.ownershipType} />
                        </div>
                      </td>
                      <td className="px-4 py-3.5">
                        <Link
                          to={`/farmers/${b.farmerId}`}
                          className="font-medium text-ink hover:text-brand hover:underline"
                        >
                          {b.farmerName}
                        </Link>
                        {b.procurementCode ? (
                          <p>
                            <Link
                              to={`/procurements/${b.procurementId}`}
                              className="font-mono text-[11px] text-ink-muted hover:text-brand hover:underline"
                            >
                              {b.procurementCode}
                            </Link>
                          </p>
                        ) : (
                          <p className="text-[11px] text-ink-muted">Farmer-supplied paddy</p>
                        )}
                      </td>
                      <td className="px-4 py-3.5 whitespace-nowrap text-xs text-ink-secondary">
                        {formatDateOnly(b.millingDate)}
                      </td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-xs font-medium text-ink">
                        {formatWeight(b.inputPaddyWeight)}
                      </td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-xs font-semibold text-success">
                        {formatWeight(b.totalOutputWeight)}
                      </td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-xs text-ink-secondary">
                        {formatWeight(b.processingLossWeight)}
                      </td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-xs font-medium text-ink">
                        {formatCurrency(b.totalMillingCharge)}
                      </td>
                      <td className="px-4 py-3.5">
                        <PaymentStatusBadge status={b.paymentStatus} />
                      </td>
                      <td className="px-5 py-3.5">
                        <div className="flex items-center justify-end gap-1">
                          <Link
                            to={`/milling/${b.id}`}
                            className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-ink-muted transition-colors hover:bg-canvas hover:text-brand"
                            title="View batch details"
                            aria-label={`View ${b.batchCode}`}
                          >
                            <Eye className="h-4 w-4" />
                          </Link>
                          {canWrite && b.millingType === 'DIRECT_PROCUREMENT' && (
                            <button
                              type="button"
                              onClick={() => setPostTarget(b)}
                              className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-ink-muted transition-colors hover:bg-brand-soft hover:text-brand"
                              title="Post output to inventory"
                              aria-label={`Post output for ${b.batchCode}`}
                            >
                              <PackageCheck className="h-4 w-4" />
                            </button>
                          )}
                          {canWrite && (
                            <>
                              <button
                                type="button"
                                onClick={() =>
                                  setFormModal({ open: true, mode: 'edit', batch: b })
                                }
                                className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-ink-muted transition-colors hover:bg-canvas hover:text-ink"
                                title="Edit batch"
                                aria-label={`Edit ${b.batchCode}`}
                              >
                                <Pencil className="h-4 w-4" />
                              </button>
                              <button
                                type="button"
                                onClick={() => setDeactivateTarget(b)}
                                className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-ink-muted transition-colors hover:bg-danger-soft hover:text-danger"
                                title="Deactivate batch"
                                aria-label={`Deactivate ${b.batchCode}`}
                              >
                                <Trash2 className="h-4 w-4" />
                              </button>
                            </>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Mobile / Tablet card list */}
            <div className="divide-y divide-line lg:hidden">
              {paginatedRows.map((b) => (
                <div key={b.id} className="space-y-3 p-4">
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <Link
                        to={`/milling/${b.id}`}
                        className="font-mono text-xs font-semibold text-brand hover:underline"
                      >
                        {b.batchCode}
                      </Link>
                      <p className="mt-0.5 truncate text-sm font-semibold text-ink">
                        {b.farmerName}
                      </p>
                      <p className="text-xs text-ink-muted">
                        {formatDateOnly(b.millingDate)} · {b.paddyVariety}
                      </p>
                    </div>
                    <MillingTypeBadge type={b.millingType} />
                  </div>

                  <div className="grid grid-cols-3 gap-2 rounded-lg bg-surface-subtle p-2.5 text-xs">
                    <div>
                      <p className="text-ink-muted">Input</p>
                      <p className="tabular-nums font-semibold text-ink">
                        {formatWeight(b.inputPaddyWeight)}
                      </p>
                    </div>
                    <div>
                      <p className="text-ink-muted">Output</p>
                      <p className="tabular-nums font-semibold text-success">
                        {formatWeight(b.totalOutputWeight)}
                      </p>
                    </div>
                    <div>
                      <p className="text-ink-muted">Loss</p>
                      <p className="tabular-nums font-semibold text-ink">
                        {formatWeight(b.processingLossWeight)}
                      </p>
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <Link to={`/milling/${b.id}`}>
                      <Button variant="outline" size="sm">
                        <Eye className="h-3.5 w-3.5" />
                        Details
                      </Button>
                    </Link>
                    {canWrite && b.millingType === 'DIRECT_PROCUREMENT' && (
                      <Button variant="outline" size="sm" onClick={() => setPostTarget(b)}>
                        <PackageCheck className="h-3.5 w-3.5" />
                        Post
                      </Button>
                    )}
                    {canWrite && (
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => setFormModal({ open: true, mode: 'edit', batch: b })}
                      >
                        <Pencil className="h-3.5 w-3.5" />
                        Edit
                      </Button>
                    )}
                  </div>
                </div>
              ))}
            </div>

            {/* Pagination */}
            <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line bg-surface-subtle px-5 py-3 text-xs">
              <div className="flex items-center gap-2 text-ink-muted">
                <span>Rows per page:</span>
                <select
                  value={pageSize}
                  onChange={(e) => {
                    setPageSize(Number(e.target.value));
                    setPage(1);
                  }}
                  className="h-8 rounded-md border border-line-strong bg-white px-2 text-xs text-ink"
                >
                  {PAGE_SIZES.map((size) => (
                    <option key={size} value={size}>
                      {size}
                    </option>
                  ))}
                </select>
                <span>
                  {(safePage - 1) * pageSize + 1}–
                  {Math.min(safePage * pageSize, filteredAndSorted.length)} of{' '}
                  {filteredAndSorted.length}
                </span>
              </div>

              <div className="flex items-center gap-1.5">
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setPage((p) => Math.max(1, p - 1))}
                  disabled={safePage <= 1}
                >
                  <ChevronLeft className="h-3.5 w-3.5" />
                  Prev
                </Button>
                <span className="px-2 tabular-nums font-medium text-ink">
                  Page {safePage} / {totalPages}
                </span>
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                  disabled={safePage >= totalPages}
                >
                  Next
                  <ChevronRight className="h-3.5 w-3.5" />
                </Button>
              </div>
            </div>
          </>
        )}
      </Card>

      {/* Dialogs */}
      <MillingBatchFormModal
        open={formModal.open}
        mode={formModal.mode}
        activeFarmers={activeFarmers}
        initialBatch={formModal.batch}
        onClose={() => setFormModal({ open: false, mode: 'create', batch: null })}
        onSaved={handleSaved}
      />

      <PostMillingOutputDialog
        batch={postTarget}
        onClose={() => setPostTarget(null)}
        onPosted={(res) => {
          showToast({
            title: res.alreadyPosted ? 'Already posted' : 'Output posted to inventory',
            description: res.alreadyPosted
              ? `${res.batchCode} had existing MILLING transactions; no stock duplicated.`
              : `${res.batchCode}: posted ${res.itemsPosted} item(s).`,
            variant: res.alreadyPosted ? 'info' : 'success',
          });
        }}
      />

      <DeactivateMillingDialog
        batch={deactivateTarget}
        onClose={() => setDeactivateTarget(null)}
        onDeactivated={handleDeactivated}
      />
    </div>
  );
}
