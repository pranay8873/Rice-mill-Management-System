import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  ArrowDownUp,
  Banknote,
  ChevronLeft,
  ChevronRight,
  Eye,
  IndianRupee,
  Pencil,
  Plus,
  RefreshCw,
  Scale,
  Search,
  Trash2,
  Wallet,
  Wheat,
  X,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { getDashboardProcurement } from '../api/dashboardApi';
import { getActiveFarmers, getAllFarmers } from '../api/farmerApi';
import {
  getAllProcurements,
  getProcurementsByDateRange,
  getProcurementsByFarmer,
  searchProcurementsByFarmer,
} from '../api/procurementApi';
import { DeactivateProcurementDialog } from '../components/procurements/DeactivateProcurementDialog';
import { PaymentStatusBadge } from '../components/procurements/PaymentStatusBadge';
import { ProcurementFormModal } from '../components/procurements/ProcurementFormModal';
import { RecordPaymentModal } from '../components/procurements/RecordPaymentModal';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { normalizeApiError } from '../lib/errors';
import { formatCount, formatCurrency, formatDateOnly, formatWeight } from '../lib/format';
import type { DashboardProcurementDTO } from '../types/dashboard';
import type { Farmer } from '../types/farmer';
import type { PaymentStatus, Procurement } from '../types/procurement';

type StatusFilter = 'ALL' | PaymentStatus;
type SortKey =
  | 'date_desc'
  | 'date_asc'
  | 'code_desc'
  | 'farmer_asc'
  | 'total_desc'
  | 'balance_desc';

const PAGE_SIZES = [10, 25, 50] as const;

export default function ProcurementsPage() {
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [procurements, setProcurements] = useState<Procurement[]>([]);
  const [dashboardStats, setDashboardStats] = useState<DashboardProcurementDTO | null>(null);
  const [allFarmers, setAllFarmers] = useState<Farmer[]>([]);
  const [activeFarmers, setActiveFarmers] = useState<Farmer[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Filters
  const [searchInput, setSearchInput] = useState('');
  const debouncedSearch = useDebouncedValue(searchInput, 250);
  const [farmerFilter, setFarmerFilter] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [dateError, setDateError] = useState<string | null>(null);

  // Sort & Pagination
  const [sortBy, setSortBy] = useState<SortKey>('date_desc');
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState<number>(10);

  // Modals
  const [formModal, setFormModal] = useState<{
    open: boolean;
    mode: 'create' | 'edit';
    procurement: Procurement | null;
  }>({ open: false, mode: 'create', procurement: null });
  const [paymentTarget, setPaymentTarget] = useState<Procurement | null>(null);
  const [deactivateTarget, setDeactivateTarget] = useState<Procurement | null>(null);
  const [recentlySaved, setRecentlySaved] = useState<Procurement | null>(null);

  const listAbortRef = useRef<AbortController | null>(null);

  // Load farmer reference lists once (used for dropdown filter + create/edit modal)
  useEffect(() => {
    const controller = new AbortController();
    Promise.all([getAllFarmers(controller.signal), getActiveFarmers(controller.signal)])
      .then(([all, active]) => {
        if (controller.signal.aborted) return;
        setAllFarmers(all);
        setActiveFarmers(active);
      })
      .catch(() => {
        // Non-blocking: procurement list can still load; modal will show empty notice if needed
      });
    return () => controller.abort();
  }, []);

  const fetchProcurementsAndStats = useCallback(
    async (options?: { showSpinner?: boolean }) => {
      if (startDate && endDate && startDate > endDate) {
        setDateError('Start date cannot be after end date.');
        return;
      }
      setDateError(null);

      listAbortRef.current?.abort();
      const controller = new AbortController();
      listAbortRef.current = controller;

      if (options?.showSpinner) {
        setRefreshing(true);
      } else {
        setLoading(true);
      }
      setError(null);

      try {
        const trimmedSearch = debouncedSearch.trim();
        const looksLikeCode = /^proc-/i.test(trimmedSearch);
        const hasDateRange = Boolean(startDate && endDate);
        const dateParams =
          startDate || endDate
            ? {
                ...(startDate ? { startDate } : {}),
                ...(endDate ? { endDate } : {}),
              }
            : undefined;

        let listPromise: Promise<Procurement[]>;
        if (farmerFilter !== 'ALL') {
          listPromise = getProcurementsByFarmer(farmerFilter, controller.signal);
        } else if (hasDateRange) {
          listPromise = getProcurementsByDateRange(startDate, endDate, controller.signal);
        } else if (trimmedSearch && !looksLikeCode) {
          listPromise = searchProcurementsByFarmer(trimmedSearch, controller.signal);
        } else {
          listPromise = getAllProcurements(controller.signal);
        }

        const [rows, stats] = await Promise.all([
          listPromise,
          getDashboardProcurement(dateParams, controller.signal),
        ]);

        if (!controller.signal.aborted) {
          setProcurements(rows);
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
    void fetchProcurementsAndStats();
    return () => listAbortRef.current?.abort();
  }, [fetchProcurementsAndStats]);

  // Apply remaining local filters (code search, single-sided date, payment status) + sorting
  const filteredAndSorted = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase();

    const filtered = procurements.filter((p) => {
      if (statusFilter !== 'ALL' && p.paymentStatus !== statusFilter) return false;
      if (startDate && p.procurementDate < startDate) return false;
      if (endDate && p.procurementDate > endDate) return false;
      if (q) {
        const matchCode = p.procurementCode.toLowerCase().includes(q);
        const matchFarmer = p.farmerName.toLowerCase().includes(q);
        const matchVariety = p.paddyVariety.toLowerCase().includes(q);
        if (!matchCode && !matchFarmer && !matchVariety) return false;
      }
      return true;
    });

    return [...filtered].sort((a, b) => {
      switch (sortBy) {
        case 'date_asc':
          return a.procurementDate.localeCompare(b.procurementDate) || a.id - b.id;
        case 'code_desc':
          return b.procurementCode.localeCompare(a.procurementCode);
        case 'farmer_asc':
          return a.farmerName.localeCompare(b.farmerName);
        case 'total_desc':
          return b.totalAmount - a.totalAmount;
        case 'balance_desc':
          return b.balanceAmount - a.balanceAmount;
        case 'date_desc':
        default:
          return b.procurementDate.localeCompare(a.procurementDate) || b.id - a.id;
      }
    });
  }, [procurements, statusFilter, debouncedSearch, startDate, endDate, sortBy]);

  // Payment status breakdown computed directly from loaded real backend records
  const statusBreakdown = useMemo(() => {
    let paid = 0;
    let partial = 0;
    let unpaid = 0;
    for (const p of procurements) {
      if (p.paymentStatus === 'PAID') paid += 1;
      else if (p.paymentStatus === 'PARTIALLY_PAID') partial += 1;
      else unpaid += 1;
    }
    const total = procurements.length;
    return { paid, partial, unpaid, total };
  }, [procurements]);

  const totalPages = Math.max(1, Math.ceil(filteredAndSorted.length / pageSize));
  const safePage = Math.min(page, totalPages);
  const paginatedRows = useMemo(() => {
    const start = (safePage - 1) * pageSize;
    return filteredAndSorted.slice(start, start + pageSize);
  }, [filteredAndSorted, safePage, pageSize]);

  const hasActiveFilters = Boolean(
    searchInput.trim() || farmerFilter !== 'ALL' || statusFilter !== 'ALL' || startDate || endDate,
  );

  function clearFilters() {
    setSearchInput('');
    setFarmerFilter('ALL');
    setStatusFilter('ALL');
    setStartDate('');
    setEndDate('');
    setDateError(null);
    setPage(1);
  }

  function handleSaved(saved: Procurement, mode: 'create' | 'edit') {
    setFormModal({ open: false, mode: 'create', procurement: null });
    setRecentlySaved(saved);
    showToast({
      title: mode === 'create' ? 'Procurement recorded' : 'Procurement updated',
      description: `${saved.procurementCode} · ${formatCurrency(saved.totalAmount)} (${saved.paymentStatus.replace('_', ' ')})`,
      variant: 'success',
    });
    void fetchProcurementsAndStats({ showSpinner: true });
  }

  function handlePaymentUpdated(updated: Procurement) {
    setPaymentTarget(null);
    setRecentlySaved(updated);
    showToast({
      title: 'Payment updated',
      description: `${updated.procurementCode} paid total is now ${formatCurrency(updated.paidAmount)}.`,
      variant: 'success',
    });
    void fetchProcurementsAndStats({ showSpinner: true });
  }

  function handleDeactivated(updated: Procurement) {
    setDeactivateTarget(null);
    showToast({
      title: 'Procurement deactivated',
      description: `${updated.procurementCode} removed from active list and journal entry reversed.`,
      variant: 'info',
    });
    void fetchProcurementsAndStats({ showSpinner: true });
  }

  const paidPct = statusBreakdown.total > 0 ? (statusBreakdown.paid / statusBreakdown.total) * 100 : 0;
  const partialPct =
    statusBreakdown.total > 0 ? (statusBreakdown.partial / statusBreakdown.total) * 100 : 0;
  const unpaidPct =
    statusBreakdown.total > 0 ? (statusBreakdown.unpaid / statusBreakdown.total) * 100 : 0;

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">
            Mill Operations
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink">Paddy Procurements</h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Inward paddy purchases, net weight calculations, farmer payables, and payment status.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <Button
            variant="outline"
            size="sm"
            onClick={() => void fetchProcurementsAndStats({ showSpinner: true })}
            isLoading={refreshing}
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && (
            <Button
              variant="primary"
              size="sm"
              onClick={() => setFormModal({ open: true, mode: 'create', procurement: null })}
            >
              <Plus className="h-4 w-4" />
              New Procurement
            </Button>
          )}
        </div>
      </div>

      {/* KPI Dashboard backed by GET /api/v1/dashboard/procurement */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Procurements
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-20" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCount(dashboardStats?.procurementCount)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                {startDate || endDate ? 'Within selected date filter' : 'Active procurement records'}
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-brand-soft text-brand">
              <Wheat className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Paddy Quantity
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatWeight(dashboardStats?.totalQuantity)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Net weight (gross minus tare)</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-grain-soft text-[#8a5b14]">
              <Scale className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Procurement Value
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-32" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCurrency(dashboardStats?.totalAmount)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Gross purchase obligation</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-info-soft text-info">
              <IndianRupee className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Paid Amount
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-32" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-success">
                  {formatCurrency(dashboardStats?.totalPaidAmount)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Settled to farmers</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-emerald-200 bg-success-soft text-success">
              <Banknote className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Outstanding Payables
              </p>
              {loading && !dashboardStats ? (
                <Skeleton className="mt-2 h-7 w-32" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-danger">
                  {formatCurrency(dashboardStats?.totalOutstanding)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Remaining balance due to farmers</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-red-200 bg-danger-soft text-danger">
              <Wallet className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
            Status Breakdown
          </p>
          {loading && procurements.length === 0 ? (
            <Skeleton className="mt-3 h-10 w-full" />
          ) : (
            <div className="mt-2.5 space-y-2.5">
              <div className="flex h-2.5 w-full overflow-hidden rounded-full bg-canvas">
                {paidPct > 0 && (
                  <div
                    className="bg-emerald-500 transition-all"
                    style={{ width: `${paidPct}%` }}
                    title={`Paid: ${statusBreakdown.paid}`}
                  />
                )}
                {partialPct > 0 && (
                  <div
                    className="bg-amber-500 transition-all"
                    style={{ width: `${partialPct}%` }}
                    title={`Partially Paid: ${statusBreakdown.partial}`}
                  />
                )}
                {unpaidPct > 0 && (
                  <div
                    className="bg-red-500 transition-all"
                    style={{ width: `${unpaidPct}%` }}
                    title={`Unpaid: ${statusBreakdown.unpaid}`}
                  />
                )}
              </div>
              <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                <span className="inline-flex items-center gap-1.5 text-ink-secondary">
                  <span className="h-2 w-2 rounded-full bg-emerald-500" />
                  Paid: <strong className="tabular-nums text-ink">{statusBreakdown.paid}</strong>
                </span>
                <span className="inline-flex items-center gap-1.5 text-ink-secondary">
                  <span className="h-2 w-2 rounded-full bg-amber-500" />
                  Partial:{' '}
                  <strong className="tabular-nums text-ink">{statusBreakdown.partial}</strong>
                </span>
                <span className="inline-flex items-center gap-1.5 text-ink-secondary">
                  <span className="h-2 w-2 rounded-full bg-red-500" />
                  Unpaid: <strong className="tabular-nums text-ink">{statusBreakdown.unpaid}</strong>
                </span>
              </div>
            </div>
          )}
        </Card>
      </div>

      {recentlySaved && (
        <Alert variant="success" title={`Saved ${recentlySaved.procurementCode}`}>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>
              Farmer: {recentlySaved.farmerName} · Net {formatWeight(recentlySaved.netWeight)} ·
              Total {formatCurrency(recentlySaved.totalAmount)} · Balance{' '}
              {formatCurrency(recentlySaved.balanceAmount)}
            </span>
            <div className="flex items-center gap-3">
              <Link
                to={`/procurements/${recentlySaved.id}`}
                className="text-xs font-semibold text-brand hover:underline"
              >
                View details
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
              placeholder="Search procurement code, farmer, or variety…"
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
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as StatusFilter);
              setPage(1);
            }}
            aria-label="Filter by payment status"
            className="h-10 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:ring-2 focus:ring-brand/15 focus:outline-none"
          >
            <option value="ALL">All Payment Statuses</option>
            <option value="UNPAID">Unpaid</option>
            <option value="PARTIALLY_PAID">Partially Paid</option>
            <option value="PAID">Paid</option>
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

        {dateError && (
          <p className="mt-2 text-xs font-medium text-danger">{dateError}</p>
        )}

        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-line pt-3">
          <div className="flex flex-wrap items-center gap-2 text-xs text-ink-muted">
            <span>
              Showing <strong className="tabular-nums text-ink">{filteredAndSorted.length}</strong>{' '}
              record{filteredAndSorted.length === 1 ? '' : 's'}
            </span>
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
              aria-label="Sort procurements"
              className="h-8 rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink focus:border-brand focus:outline-none"
            >
              <option value="date_desc">Date: Newest first</option>
              <option value="date_asc">Date: Oldest first</option>
              <option value="code_desc">Code: Z–A</option>
              <option value="farmer_asc">Farmer: A–Z</option>
              <option value="total_desc">Total Value: High–Low</option>
              <option value="balance_desc">Balance Due: High–Low</option>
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
              title="Unable to load procurements"
              message={error}
              onRetry={() => void fetchProcurementsAndStats()}
            />
          </div>
        ) : paginatedRows.length === 0 ? (
          <div className="p-8">
            <EmptyState
              icon={Wheat}
              title={hasActiveFilters ? 'No matching procurements' : 'No procurements recorded yet'}
              description={
                hasActiveFilters
                  ? 'Try adjusting your search query, farmer selection, date range, or payment status filter.'
                  : 'Record your first inward paddy purchase from an active farmer to start tracking weights and payables.'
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
                    onClick={() => setFormModal({ open: true, mode: 'create', procurement: null })}
                  >
                    <Plus className="h-4 w-4" />
                    New Procurement
                  </Button>
                ) : undefined
              }
            />
          </div>
        ) : (
          <>
            {/* Desktop table */}
            <div className="hidden overflow-x-auto lg:block">
              <table className="w-full min-w-[920px] text-left text-sm">
                <thead>
                  <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                    <th className="px-5 py-3.5">Code</th>
                    <th className="px-4 py-3.5">Farmer</th>
                    <th className="px-4 py-3.5">Date</th>
                    <th className="px-4 py-3.5">Variety</th>
                    <th className="px-4 py-3.5 text-right">Net Weight</th>
                    <th className="px-4 py-3.5 text-right">Rate / kg</th>
                    <th className="px-4 py-3.5 text-right">Total</th>
                    <th className="px-4 py-3.5 text-right">Balance</th>
                    <th className="px-4 py-3.5">Status</th>
                    <th className="px-5 py-3.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {paginatedRows.map((p) => (
                    <tr
                      key={p.id}
                      className="transition-colors hover:bg-surface-subtle/70"
                    >
                      <td className="px-5 py-3.5">
                        <Link
                          to={`/procurements/${p.id}`}
                          className="font-mono text-xs font-semibold text-brand hover:underline"
                        >
                          {p.procurementCode}
                        </Link>
                      </td>
                      <td className="px-4 py-3.5">
                        <Link
                          to={`/farmers/${p.farmerId}`}
                          className="font-medium text-ink hover:text-brand hover:underline"
                        >
                          {p.farmerName}
                        </Link>
                        {p.farmerPhoneNumber && (
                          <p className="text-[11px] text-ink-muted">{p.farmerPhoneNumber}</p>
                        )}
                      </td>
                      <td className="px-4 py-3.5 whitespace-nowrap text-xs text-ink-secondary">
                        {formatDateOnly(p.procurementDate)}
                      </td>
                      <td className="px-4 py-3.5 text-xs font-medium text-ink">
                        {p.paddyVariety}
                      </td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-xs font-medium text-ink">
                        {formatWeight(p.netWeight)}
                      </td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-xs text-ink-secondary">
                        {formatCurrency(p.pricePerKg)}
                      </td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-xs font-semibold text-ink">
                        {formatCurrency(p.totalAmount)}
                      </td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-xs font-semibold">
                        <span className={p.balanceAmount > 0 ? 'text-danger' : 'text-success'}>
                          {formatCurrency(p.balanceAmount)}
                        </span>
                      </td>
                      <td className="px-4 py-3.5">
                        <PaymentStatusBadge status={p.paymentStatus} />
                      </td>
                      <td className="px-5 py-3.5">
                        <div className="flex items-center justify-end gap-1">
                          <Link
                            to={`/procurements/${p.id}`}
                            className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-ink-muted transition-colors hover:bg-canvas hover:text-brand"
                            title="View details"
                            aria-label={`View ${p.procurementCode}`}
                          >
                            <Eye className="h-4 w-4" />
                          </Link>
                          {canWrite && p.balanceAmount > 0 && (
                            <button
                              type="button"
                              onClick={() => setPaymentTarget(p)}
                              className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-ink-muted transition-colors hover:bg-success-soft hover:text-success"
                              title="Update payment"
                              aria-label={`Update payment for ${p.procurementCode}`}
                            >
                              <Banknote className="h-4 w-4" />
                            </button>
                          )}
                          {canWrite && (
                            <>
                              <button
                                type="button"
                                onClick={() =>
                                  setFormModal({ open: true, mode: 'edit', procurement: p })
                                }
                                className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-ink-muted transition-colors hover:bg-canvas hover:text-ink"
                                title="Edit procurement"
                                aria-label={`Edit ${p.procurementCode}`}
                              >
                                <Pencil className="h-4 w-4" />
                              </button>
                              <button
                                type="button"
                                onClick={() => setDeactivateTarget(p)}
                                className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-ink-muted transition-colors hover:bg-danger-soft hover:text-danger"
                                title="Deactivate procurement"
                                aria-label={`Deactivate ${p.procurementCode}`}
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
              {paginatedRows.map((p) => (
                <div key={p.id} className="space-y-3 p-4">
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <Link
                        to={`/procurements/${p.id}`}
                        className="font-mono text-xs font-semibold text-brand hover:underline"
                      >
                        {p.procurementCode}
                      </Link>
                      <p className="mt-0.5 truncate text-sm font-semibold text-ink">
                        {p.farmerName}
                      </p>
                      <p className="text-xs text-ink-muted">
                        {formatDateOnly(p.procurementDate)} · {p.paddyVariety}
                      </p>
                    </div>
                    <PaymentStatusBadge status={p.paymentStatus} />
                  </div>

                  <div className="grid grid-cols-3 gap-2 rounded-lg bg-surface-subtle p-2.5 text-xs">
                    <div>
                      <p className="text-ink-muted">Net Weight</p>
                      <p className="tabular-nums font-semibold text-ink">
                        {formatWeight(p.netWeight)}
                      </p>
                    </div>
                    <div>
                      <p className="text-ink-muted">Total</p>
                      <p className="tabular-nums font-semibold text-ink">
                        {formatCurrency(p.totalAmount)}
                      </p>
                    </div>
                    <div>
                      <p className="text-ink-muted">Balance</p>
                      <p
                        className={`tabular-nums font-semibold ${
                          p.balanceAmount > 0 ? 'text-danger' : 'text-success'
                        }`}
                      >
                        {formatCurrency(p.balanceAmount)}
                      </p>
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <Link to={`/procurements/${p.id}`}>
                      <Button variant="outline" size="sm">
                        <Eye className="h-3.5 w-3.5" />
                        Details
                      </Button>
                    </Link>
                    {canWrite && p.balanceAmount > 0 && (
                      <Button variant="outline" size="sm" onClick={() => setPaymentTarget(p)}>
                        <Banknote className="h-3.5 w-3.5" />
                        Pay
                      </Button>
                    )}
                    {canWrite && (
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => setFormModal({ open: true, mode: 'edit', procurement: p })}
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

      {/* Modals */}
      <ProcurementFormModal
        open={formModal.open}
        mode={formModal.mode}
        activeFarmers={activeFarmers}
        initialProcurement={formModal.procurement}
        onClose={() => setFormModal({ open: false, mode: 'create', procurement: null })}
        onSaved={handleSaved}
      />

      <RecordPaymentModal
        open={Boolean(paymentTarget)}
        procurement={paymentTarget}
        onClose={() => setPaymentTarget(null)}
        onSaved={handlePaymentUpdated}
      />

      <DeactivateProcurementDialog
        procurement={deactivateTarget}
        onClose={() => setDeactivateTarget(null)}
        onDeactivated={handleDeactivated}
      />
    </div>
  );
}
