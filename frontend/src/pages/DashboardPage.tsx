import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  Activity,
  AlertTriangle,
  ArrowDownUp,
  ArrowUpRight,
  BookOpen,
  Boxes,
  Calendar,
  Cog,
  IndianRupee,
  RefreshCw,
  Search,
  ShoppingCart,
  Tractor,
  Wheat,
  type LucideIcon,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  getDashboardAccounting,
  getDashboardInventory,
  getDashboardMilling,
  getDashboardOverview,
  getDashboardProcurement,
  getDashboardRecentActivities,
  getDashboardSales,
} from '../api/dashboardApi';
import { Alert } from '../components/ui/Alert';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { normalizeApiError } from '../lib/errors';
import {
  formatCount,
  formatCurrency,
  formatDateTime,
  formatPercent,
  formatWeight,
  toIsoDateInput,
} from '../lib/format';
import type {
  DashboardAccountingDTO,
  DashboardDateParams,
  DashboardInventoryDTO,
  DashboardMillingDTO,
  DashboardOverviewDTO,
  DashboardProcurementDTO,
  DashboardRecentActivityDTO,
  DashboardSalesDTO,
} from '../types/dashboard';

interface SectionState<T> {
  data: T | null;
  loading: boolean;
  error: string | null;
}

const initialSection = <T,>(): SectionState<T> => ({
  data: null,
  loading: true,
  error: null,
});

type PresetKey = 'all' | '7d' | '30d' | 'month' | 'custom';

function computePresetDates(preset: PresetKey): DashboardDateParams {
  if (preset === 'all') return {};
  const today = new Date();
  const end = toIsoDateInput(today);

  if (preset === '7d') {
    const start = new Date(today);
    start.setDate(today.getDate() - 6);
    return { startDate: toIsoDateInput(start), endDate: end };
  }
  if (preset === '30d') {
    const start = new Date(today);
    start.setDate(today.getDate() - 29);
    return { startDate: toIsoDateInput(start), endDate: end };
  }
  if (preset === 'month') {
    const start = new Date(today.getFullYear(), today.getMonth(), 1);
    return { startDate: toIsoDateInput(start), endDate: end };
  }
  return {};
}

function getActivityBadgeVariant(
  type: string | null | undefined,
): 'brand' | 'grain' | 'success' | 'warning' | 'info' | 'neutral' {
  switch ((type ?? '').toLowerCase()) {
    case 'procurement':
      return 'grain';
    case 'milling':
      return 'brand';
    case 'sales':
      return 'success';
    case 'inventory':
      return 'info';
    case 'accounting':
      return 'warning';
    default:
      return 'neutral';
  }
}

function KpiCard({
  label,
  value,
  subtext,
  icon: Icon,
  accent = 'brand',
  loading,
}: {
  label: string;
  value: string;
  subtext: string;
  icon: LucideIcon;
  accent?: 'brand' | 'grain' | 'info' | 'success';
  loading: boolean;
}) {
  const accentBg = {
    brand: 'bg-brand-soft text-brand',
    grain: 'bg-grain-soft text-[#9a6719]',
    info: 'bg-info-soft text-info',
    success: 'bg-success-soft text-success',
  }[accent];

  return (
    <Card className="transition-all duration-150 hover:border-line-strong">
      <div className="p-5">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">{label}</p>
            {loading ? (
              <Skeleton className="mt-3 h-7 w-28" />
            ) : (
              <p className="tabular-nums mt-2 truncate text-2xl font-bold tracking-tight text-ink">
                {value}
              </p>
            )}
          </div>
          <div className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${accentBg}`}>
            <Icon className="h-5 w-5" />
          </div>
        </div>
        {loading ? (
          <Skeleton className="mt-3 h-3.5 w-36" />
        ) : (
          <p className="mt-2.5 truncate text-xs text-ink-secondary">{subtext}</p>
        )}
      </div>
    </Card>
  );
}

function MetricRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-center justify-between gap-4 py-2.5 text-sm">
      <span className="text-ink-secondary">{label}</span>
      <span className="tabular-nums font-semibold text-ink">{value}</span>
    </div>
  );
}

function SummaryNote({ label, text }: { label: string; text: string | null | undefined }) {
  if (!text || !text.trim()) return null;
  return (
    <div className="mt-3 rounded-xl border border-line bg-surface-subtle px-3 py-2.5">
      <p className="text-[10px] font-semibold tracking-wider text-ink-muted uppercase">{label}</p>
      <p className="mt-1 break-words text-xs leading-relaxed text-ink-secondary">{text}</p>
    </div>
  );
}

export default function DashboardPage() {
  const { user, hasAnyRole } = useAuth();
  const canViewAccounting = hasAnyRole(['ADMIN', 'MANAGER', 'ACCOUNTANT']);

  const [preset, setPreset] = useState<PresetKey>('all');
  const [dateParams, setDateParams] = useState<DashboardDateParams>({});
  const [draftStart, setDraftStart] = useState('');
  const [draftEnd, setDraftEnd] = useState('');
  const [dateError, setDateError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);
  const [isRefreshing, setIsRefreshing] = useState(false);

  const [overview, setOverview] = useState<SectionState<DashboardOverviewDTO>>(initialSection);
  const [procurement, setProcurement] =
    useState<SectionState<DashboardProcurementDTO>>(initialSection);
  const [milling, setMilling] = useState<SectionState<DashboardMillingDTO>>(initialSection);
  const [inventory, setInventory] = useState<SectionState<DashboardInventoryDTO>>(initialSection);
  const [sales, setSales] = useState<SectionState<DashboardSalesDTO>>(initialSection);
  const [accounting, setAccounting] =
    useState<SectionState<DashboardAccountingDTO>>(initialSection);
  const [activities, setActivities] =
    useState<SectionState<DashboardRecentActivityDTO[]>>(initialSection);
  const [activitySearch, setActivitySearch] = useState('');
  const [activityTypeFilter, setActivityTypeFilter] = useState<string>('ALL');
  const [activitySortDir, setActivitySortDir] = useState<'desc' | 'asc'>('desc');
  const debouncedActivitySearch = useDebouncedValue(activitySearch, 200);

  const activeAbortRef = useRef<AbortController | null>(null);

  const fetchDashboardData = useCallback(
    async (params: DashboardDateParams) => {
      // Cancel any in-flight request batch when filters change or refresh is re-triggered
      activeAbortRef.current?.abort();
      const controller = new AbortController();
      activeAbortRef.current = controller;
      const { signal } = controller;

      setIsRefreshing(true);
      setOverview((prev) => ({ ...prev, loading: true, error: null }));
      setProcurement((prev) => ({ ...prev, loading: true, error: null }));
      setMilling((prev) => ({ ...prev, loading: true, error: null }));
      setInventory((prev) => ({ ...prev, loading: true, error: null }));
      setSales((prev) => ({ ...prev, loading: true, error: null }));
      setActivities((prev) => ({ ...prev, loading: true, error: null }));
      if (canViewAccounting) {
        setAccounting((prev) => ({ ...prev, loading: true, error: null }));
      } else {
        setAccounting({ data: null, loading: false, error: null });
      }

      const handleSection = <T,>(
        promise: Promise<T>,
        setter: React.Dispatch<React.SetStateAction<SectionState<T>>>,
      ) =>
        promise
          .then((data) => {
            if (!signal.aborted) {
              setter({ data, loading: false, error: null });
            }
          })
          .catch((error) => {
            if (axios.isCancel(error) || signal.aborted) return;
            setter({
              data: null,
              loading: false,
              error: normalizeApiError(error).message,
            });
          });

      const tasks: Promise<unknown>[] = [
        handleSection(getDashboardOverview(params, signal), setOverview),
        handleSection(getDashboardProcurement(params, signal), setProcurement),
        handleSection(getDashboardMilling(params, signal), setMilling),
        handleSection(getDashboardInventory(params, signal), setInventory),
        handleSection(getDashboardSales(params, signal), setSales),
        handleSection(getDashboardRecentActivities(params, signal), setActivities),
      ];

      if (canViewAccounting) {
        tasks.push(handleSection(getDashboardAccounting(params, signal), setAccounting));
      }

      await Promise.allSettled(tasks);

      if (!signal.aborted) {
        setIsRefreshing(false);
        setLastUpdated(new Date());
      }
    },
    [canViewAccounting],
  );

  useEffect(() => {
    void fetchDashboardData(dateParams);
    return () => {
      activeAbortRef.current?.abort();
    };
  }, [dateParams, fetchDashboardData]);

  function selectPreset(nextPreset: PresetKey) {
    setPreset(nextPreset);
    setDateError(null);
    if (nextPreset === 'custom') return;
    const computed = computePresetDates(nextPreset);
    setDraftStart(computed.startDate ?? '');
    setDraftEnd(computed.endDate ?? '');
    setDateParams(computed);
  }

  function applyCustomDates() {
    if (draftStart && draftEnd && draftStart > draftEnd) {
      setDateError('Start date cannot be after end date.');
      return;
    }
    setDateError(null);
    setDateParams({
      startDate: draftStart || undefined,
      endDate: draftEnd || undefined,
    });
  }

  const activeRangeLabel = useMemo(() => {
    if (!dateParams.startDate && !dateParams.endDate) return 'All available records';
    if (dateParams.startDate && dateParams.endDate) {
      return `${dateParams.startDate} to ${dateParams.endDate}`;
    }
    if (dateParams.startDate) return `From ${dateParams.startDate}`;
    return `Up to ${dateParams.endDate}`;
  }, [dateParams]);

  const activityTypes = useMemo(() => {
    const rows = activities.data ?? [];
    const seen = new Set<string>();
    for (const row of rows) {
      if (row.activityType && row.activityType.trim()) {
        seen.add(row.activityType.trim().toLowerCase());
      }
    }
    return ['ALL', ...Array.from(seen).sort()];
  }, [activities.data]);

  const filteredActivities = useMemo(() => {
    const rows = activities.data ?? [];
    const q = debouncedActivitySearch.trim().toLowerCase();

    return rows
      .filter((row) => {
        if (
          activityTypeFilter !== 'ALL' &&
          (row.activityType ?? '').trim().toLowerCase() !== activityTypeFilter
        ) {
          return false;
        }
        if (!q) return true;
        return (
          (row.description ?? '').toLowerCase().includes(q) ||
          (row.referenceCode ?? '').toLowerCase().includes(q) ||
          (row.activityType ?? '').toLowerCase().includes(q)
        );
      })
      .slice()
      .sort((a, b) => {
        const timeA = a.activityDate ? new Date(a.activityDate).getTime() : 0;
        const timeB = b.activityDate ? new Date(b.activityDate).getTime() : 0;
        return activitySortDir === 'desc' ? timeB - timeA : timeA - timeB;
      });
  }, [activities.data, activityTypeFilter, activitySortDir, debouncedActivitySearch]);

  const greetingName = user?.fullName?.trim().split(' ')[0] || user?.username || 'there';

  return (
    <div className="animate-fade-in space-y-6">
      {/* Page heading & live controls */}
      <section className="flex flex-col justify-between gap-4 lg:flex-row lg:items-end">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">
            Operations Command Center
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink sm:text-[26px]">
            Good day, {greetingName}
          </h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Live snapshot from your Rice Mill backend API ·{' '}
            <span className="font-medium text-ink">{activeRangeLabel}</span>
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {lastUpdated && (
            <span className="mr-1 text-xs text-ink-muted">
              Updated {lastUpdated.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
            </span>
          )}
          <Button
            variant="outline"
            size="sm"
            onClick={() => void fetchDashboardData(dateParams)}
            isLoading={isRefreshing}
          >
            <RefreshCw className={`h-3.5 w-3.5 ${isRefreshing ? 'hidden' : ''}`} />
            Refresh
          </Button>
        </div>
      </section>

      {/* Date range filter strip */}
      <Card>
        <div className="flex flex-col gap-3 px-4 py-3.5 sm:px-5 lg:flex-row lg:items-center lg:justify-between">
          <div className="flex flex-wrap items-center gap-2">
            <span className="mr-1 inline-flex items-center gap-1.5 text-xs font-semibold text-ink-secondary">
              <Calendar className="h-3.5 w-3.5 text-brand" />
              Period:
            </span>
            {(
              [
                { key: 'all', label: 'All Time' },
                { key: '7d', label: 'Last 7 Days' },
                { key: '30d', label: 'Last 30 Days' },
                { key: 'month', label: 'This Month' },
                { key: 'custom', label: 'Custom' },
              ] as { key: PresetKey; label: string }[]
            ).map((option) => (
              <button
                key={option.key}
                type="button"
                onClick={() => selectPreset(option.key)}
                className={`cursor-pointer rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors ${
                  preset === option.key
                    ? 'bg-brand text-white shadow-xs'
                    : 'bg-canvas text-ink-secondary hover:bg-[#e8ebe6] hover:text-ink'
                }`}
              >
                {option.label}
              </button>
            ))}
          </div>

          {preset === 'custom' && (
            <div className="flex flex-wrap items-center gap-2">
              <input
                type="date"
                aria-label="Start date"
                value={draftStart}
                onChange={(e) => setDraftStart(e.target.value)}
                className="h-8.5 rounded-lg border border-line-strong bg-white px-2.5 text-xs text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
              />
              <span className="text-xs text-ink-muted">to</span>
              <input
                type="date"
                aria-label="End date"
                value={draftEnd}
                onChange={(e) => setDraftEnd(e.target.value)}
                className="h-8.5 rounded-lg border border-line-strong bg-white px-2.5 text-xs text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
              />
              <Button variant="primary" size="sm" onClick={applyCustomDates}>
                Apply
              </Button>
            </div>
          )}
        </div>
        {dateError && (
          <div className="border-t border-line px-4 py-2.5 sm:px-5">
            <Alert variant="warning">{dateError}</Alert>
          </div>
        )}
      </Card>

      {/* Top Overview KPI Strip */}
      {overview.error ? (
        <Card>
          <ErrorState
            title="Unable to load overview statistics"
            message={overview.error}
            onRetry={() => void fetchDashboardData(dateParams)}
          />
        </Card>
      ) : (
        <section
          aria-label="Key performance indicators"
          className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4"
        >
          <KpiCard
            label="Active Farmers"
            value={formatCount(overview.data?.activeFarmers)}
            subtext={`${formatCount(overview.data?.totalFarmers)} total registered`}
            icon={Tractor}
            accent="brand"
            loading={overview.loading}
          />
          <KpiCard
            label="Procurement Value"
            value={formatCurrency(overview.data?.totalProcurementValue)}
            subtext={`${formatCount(overview.data?.totalProcurements)} entries · ${formatWeight(overview.data?.totalProcurementQuantity)}`}
            icon={Wheat}
            accent="grain"
            loading={overview.loading}
          />
          <KpiCard
            label="Sales Revenue"
            value={formatCurrency(overview.data?.totalSalesRevenue)}
            subtext={`${formatCount(overview.data?.totalSales)} orders · ${formatCount(overview.data?.totalCustomers)} customers`}
            icon={ShoppingCart}
            accent="success"
            loading={overview.loading}
          />
          <KpiCard
            label="Inventory Stock"
            value={formatWeight(overview.data?.totalAvailableStock)}
            subtext={`${formatCount(overview.data?.totalInventoryItems)} items · ${formatCount(overview.data?.totalMillingRecords)} milling batches`}
            icon={Boxes}
            accent="info"
            loading={overview.loading}
          />
        </section>
      )}

      {/* Module Breakdown Grid */}
      <section className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        {/* Procurement Summary */}
        <Card>
          <CardHeader
            title="Procurement"
            subtitle="Paddy purchases and farmer settlement status"
            action={
              <Link
                to="/procurements"
                className="inline-flex items-center gap-1 text-xs font-semibold text-brand hover:underline"
              >
                Module <ArrowUpRight className="h-3.5 w-3.5" />
              </Link>
            }
          />
          <CardBody>
            {procurement.loading ? (
              <div className="space-y-3">
                <Skeleton className="h-5 w-full" />
                <Skeleton className="h-5 w-5/6" />
                <Skeleton className="h-5 w-4/5" />
                <Skeleton className="h-5 w-3/4" />
              </div>
            ) : procurement.error ? (
              <ErrorState
                message={procurement.error}
                onRetry={() => void fetchDashboardData(dateParams)}
              />
            ) : (
              <div>
                <div className="divide-y divide-line">
                  <MetricRow
                    label="Procurement Entries"
                    value={formatCount(procurement.data?.procurementCount)}
                  />
                  <MetricRow
                    label="Total Quantity"
                    value={formatWeight(procurement.data?.totalQuantity)}
                  />
                  <MetricRow
                    label="Total Amount"
                    value={formatCurrency(procurement.data?.totalAmount)}
                  />
                  <MetricRow
                    label="Paid Amount"
                    value={formatCurrency(procurement.data?.totalPaidAmount)}
                  />
                  <MetricRow
                    label="Outstanding Dues"
                    value={formatCurrency(procurement.data?.totalOutstanding)}
                  />
                </div>
                <SummaryNote
                  label="Variety Breakdown"
                  text={procurement.data?.paddyVarietySummary}
                />
              </div>
            )}
          </CardBody>
        </Card>

        {/* Milling Summary */}
        <Card>
          <CardHeader
            title="Milling Performance"
            subtitle="Paddy processing, rice yield & recovery rate"
            action={
              <Link
                to="/milling"
                className="inline-flex items-center gap-1 text-xs font-semibold text-brand hover:underline"
              >
                Module <ArrowUpRight className="h-3.5 w-3.5" />
              </Link>
            }
          />
          <CardBody>
            {milling.loading ? (
              <div className="space-y-3">
                <Skeleton className="h-5 w-full" />
                <Skeleton className="h-5 w-5/6" />
                <Skeleton className="h-5 w-4/5" />
                <Skeleton className="h-5 w-3/4" />
              </div>
            ) : milling.error ? (
              <ErrorState
                message={milling.error}
                onRetry={() => void fetchDashboardData(dateParams)}
              />
            ) : (
              <div>
                <div className="mb-3 flex items-center justify-between rounded-xl border border-[#cde0d8] bg-brand-soft/60 px-4 py-3">
                  <div className="flex items-center gap-2.5">
                    <Cog className="h-4.5 w-4.5 text-brand" />
                    <span className="text-xs font-semibold text-brand-dark">
                      Milling Recovery Efficiency
                    </span>
                  </div>
                  <span className="tabular-nums text-lg font-bold text-brand-dark">
                    {formatPercent(milling.data?.millingEfficiency)}
                  </span>
                </div>
                <div className="divide-y divide-line">
                  <MetricRow
                    label="Total Operations"
                    value={formatCount(milling.data?.totalOperations)}
                  />
                  <MetricRow
                    label="Paddy Processed"
                    value={formatWeight(milling.data?.totalPaddyProcessed)}
                  />
                  <MetricRow
                    label="Rice Output"
                    value={formatWeight(milling.data?.totalRiceOutput)}
                  />
                  <MetricRow
                    label="By-Product Output"
                    value={formatWeight(milling.data?.totalByProductOutput)}
                  />
                </div>
                <SummaryNote label="Status Summary" text={milling.data?.statusSummary} />
              </div>
            )}
          </CardBody>
        </Card>

        {/* Inventory Summary */}
        <Card>
          <CardHeader
            title="Inventory Health"
            subtitle="Stock availability and replenishment alerts"
            action={
              <Link
                to="/inventory"
                className="inline-flex items-center gap-1 text-xs font-semibold text-brand hover:underline"
              >
                Module <ArrowUpRight className="h-3.5 w-3.5" />
              </Link>
            }
          />
          <CardBody>
            {inventory.loading ? (
              <div className="space-y-3">
                <Skeleton className="h-14 w-full" />
                <Skeleton className="h-5 w-4/5" />
                <Skeleton className="h-5 w-3/4" />
              </div>
            ) : inventory.error ? (
              <ErrorState
                message={inventory.error}
                onRetry={() => void fetchDashboardData(dateParams)}
              />
            ) : (
              <div>
                <div className="mb-3 grid grid-cols-2 gap-3">
                  <div className="rounded-xl border border-amber-200 bg-warning-soft px-3.5 py-3">
                    <div className="flex items-center justify-between">
                      <span className="text-[11px] font-semibold text-warning">Low Stock</span>
                      <AlertTriangle className="h-3.5 w-3.5 text-amber-600" />
                    </div>
                    <p className="tabular-nums mt-1 text-xl font-bold text-warning">
                      {formatCount(inventory.data?.lowStockCount)}
                    </p>
                  </div>
                  <div className="rounded-xl border border-red-200 bg-danger-soft px-3.5 py-3">
                    <div className="flex items-center justify-between">
                      <span className="text-[11px] font-semibold text-danger">Out of Stock</span>
                      <Boxes className="h-3.5 w-3.5 text-red-600" />
                    </div>
                    <p className="tabular-nums mt-1 text-xl font-bold text-danger">
                      {formatCount(inventory.data?.outOfStockCount)}
                    </p>
                  </div>
                </div>
                <div className="divide-y divide-line">
                  <MetricRow
                    label="Tracked Items"
                    value={formatCount(inventory.data?.totalItems)}
                  />
                  <MetricRow
                    label="Total Available Stock"
                    value={formatWeight(inventory.data?.availableStock)}
                  />
                </div>
                <SummaryNote label="Category Summary" text={inventory.data?.categorySummary} />
                <SummaryNote label="Packaging Summary" text={inventory.data?.packagingSummary} />
              </div>
            )}
          </CardBody>
        </Card>

        {/* Sales Summary */}
        <Card>
          <CardHeader
            title="Sales & Receivables"
            subtitle="Order totals, collections & outstanding payments"
            action={
              <Link
                to="/sales"
                className="inline-flex items-center gap-1 text-xs font-semibold text-brand hover:underline"
              >
                Module <ArrowUpRight className="h-3.5 w-3.5" />
              </Link>
            }
          />
          <CardBody>
            {sales.loading ? (
              <div className="space-y-3">
                <Skeleton className="h-5 w-full" />
                <Skeleton className="h-5 w-5/6" />
                <Skeleton className="h-5 w-4/5" />
                <Skeleton className="h-5 w-3/4" />
              </div>
            ) : sales.error ? (
              <ErrorState
                message={sales.error}
                onRetry={() => void fetchDashboardData(dateParams)}
              />
            ) : (
              <div>
                <div className="divide-y divide-line">
                  <MetricRow
                    label="Total Orders"
                    value={formatCount(sales.data?.totalSalesCount)}
                  />
                  <MetricRow
                    label="Total Sales Amount"
                    value={formatCurrency(sales.data?.totalSalesAmount)}
                  />
                  <MetricRow
                    label="Amount Received"
                    value={formatCurrency(sales.data?.totalAmountReceived)}
                  />
                  <MetricRow
                    label="Outstanding Payments"
                    value={formatCurrency(sales.data?.totalOutstandingPayments)}
                  />
                </div>
                <SummaryNote label="Order Status Summary" text={sales.data?.statusSummary} />
                <SummaryNote label="Top Customers" text={sales.data?.salesByCustomer} />
              </div>
            )}
          </CardBody>
        </Card>
      </section>

      {/* Role-Restricted Accounting Snapshot (ADMIN, MANAGER, ACCOUNTANT only) */}
      {canViewAccounting && (
        <Card>
          <CardHeader
            title="Financial & Accounting Overview"
            subtitle="Visible to Admin, Manager & Accountant roles · /api/v1/dashboard/accounting"
            action={
              <Badge variant="grain">
                <BookOpen className="h-3 w-3" />
                Finance
              </Badge>
            }
          />
          <CardBody>
            {accounting.loading ? (
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                {Array.from({ length: 4 }).map((_, index) => (
                  <Skeleton key={index} className="h-20 w-full rounded-xl" />
                ))}
              </div>
            ) : accounting.error ? (
              <ErrorState
                message={accounting.error}
                onRetry={() => void fetchDashboardData(dateParams)}
              />
            ) : (
              <div className="space-y-4">
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
                  {[
                    { label: 'Total Income', value: formatCurrency(accounting.data?.totalIncome) },
                    {
                      label: 'Total Expenses',
                      value: formatCurrency(accounting.data?.totalExpenses),
                    },
                    { label: 'Net Profit', value: formatCurrency(accounting.data?.netProfit) },
                    {
                      label: 'Posted Entries',
                      value: formatCount(accounting.data?.postedEntryCount),
                    },
                  ].map((stat) => (
                    <div
                      key={stat.label}
                      className="rounded-xl border border-line bg-surface-subtle p-4"
                    >
                      <p className="flex items-center gap-1.5 text-xs font-medium text-ink-muted">
                        <IndianRupee className="h-3.5 w-3.5 text-brand" />
                        {stat.label}
                      </p>
                      <p className="tabular-nums mt-1.5 text-lg font-bold text-ink">{stat.value}</p>
                    </div>
                  ))}
                </div>

                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
                  {[
                    { label: 'Cash Balance', value: formatCurrency(accounting.data?.cashBalance) },
                    { label: 'Bank Balance', value: formatCurrency(accounting.data?.bankBalance) },
                    { label: 'Receivables', value: formatCurrency(accounting.data?.receivables) },
                    { label: 'Payables', value: formatCurrency(accounting.data?.payables) },
                  ].map((stat) => (
                    <div key={stat.label} className="flex items-center justify-between rounded-xl border border-line px-4 py-3 text-sm">
                      <span className="text-ink-secondary">{stat.label}</span>
                      <span className="tabular-nums font-semibold text-ink">{stat.value}</span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </CardBody>
        </Card>
      )}

      {/* Recent Activities Table */}
      <Card>
        <CardHeader
          title="Recent Activities"
          subtitle="Latest recorded events across rice mill operations"
          action={
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative">
                <Search className="pointer-events-none absolute top-1/2 left-2.5 h-3.5 w-3.5 -translate-y-1/2 text-ink-muted" />
                <input
                  type="search"
                  aria-label="Filter recent activities"
                  placeholder="Search reference or description…"
                  value={activitySearch}
                  onChange={(e) => setActivitySearch(e.target.value)}
                  className="h-8.5 w-56 rounded-lg border border-line-strong bg-white pr-3 pl-8 text-xs text-ink placeholder:text-ink-muted focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
                />
              </div>

              {activityTypes.length > 1 && (
                <select
                  aria-label="Filter by activity type"
                  value={activityTypeFilter}
                  onChange={(e) => setActivityTypeFilter(e.target.value)}
                  className="h-8.5 cursor-pointer rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink-secondary focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
                >
                  {activityTypes.map((type) => (
                    <option key={type} value={type}>
                      {type === 'ALL' ? 'All types' : type.charAt(0).toUpperCase() + type.slice(1)}
                    </option>
                  ))}
                </select>
              )}

              <button
                type="button"
                onClick={() => setActivitySortDir((prev) => (prev === 'desc' ? 'asc' : 'desc'))}
                className="inline-flex h-8.5 cursor-pointer items-center gap-1.5 rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink-secondary transition-colors hover:bg-surface-subtle hover:text-ink"
                title="Toggle timestamp sort order"
              >
                <ArrowDownUp className="h-3.5 w-3.5" />
                {activitySortDir === 'desc' ? 'Newest' : 'Oldest'}
              </button>
            </div>
          }
        />
        {activities.loading ? (
          <CardBody className="space-y-3">
            {Array.from({ length: 4 }).map((_, index) => (
              <Skeleton key={index} className="h-11 w-full" />
            ))}
          </CardBody>
        ) : activities.error ? (
          <ErrorState
            message={activities.error}
            onRetry={() => void fetchDashboardData(dateParams)}
          />
        ) : filteredActivities.length === 0 ? (
          <EmptyState
            icon={Activity}
            title={
              activities.data && activities.data.length > 0
                ? 'No matching activities'
                : 'No recent activities found'
            }
            description={
              activities.data && activities.data.length > 0
                ? 'Try clearing your search term or activity type filter.'
                : 'No backend activity records matched the selected date range.'
            }
            action={
              activities.data && activities.data.length > 0 ? (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    setActivitySearch('');
                    setActivityTypeFilter('ALL');
                  }}
                >
                  Clear filters
                </Button>
              ) : undefined
            }
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[600px] border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                  <th className="px-5 py-3 sm:px-6">Type</th>
                  <th className="px-4 py-3">Reference</th>
                  <th className="px-4 py-3">Description</th>
                  <th className="px-5 py-3 text-right sm:px-6">Timestamp</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {filteredActivities.map((activity, idx) => (
                  <tr
                    key={activity.activityId ?? `${activity.referenceCode}-${idx}`}
                    className="transition-colors hover:bg-surface-subtle"
                  >
                    <td className="px-5 py-3.5 sm:px-6">
                      <Badge variant={getActivityBadgeVariant(activity.activityType)}>
                        {(activity.activityType || 'Event').toUpperCase()}
                      </Badge>
                    </td>
                    <td className="px-4 py-3.5 font-mono text-xs font-medium text-ink">
                      {activity.referenceCode || '—'}
                    </td>
                    <td className="px-4 py-3.5 text-ink-secondary">
                      {activity.description || 'No description provided'}
                    </td>
                    <td className="tabular-nums px-5 py-3.5 text-right text-xs text-ink-muted sm:px-6 whitespace-nowrap">
                      {formatDateTime(activity.activityDate)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}
