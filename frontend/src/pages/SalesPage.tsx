import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  ArrowDownUp,
  Ban,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Eye,
  IndianRupee,
  PackageCheck,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  ShoppingCart,
  Wallet,
  X,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { getActiveCustomers } from '../api/customerApi';
import { getDashboardSales } from '../api/dashboardApi';
import {
  getAllSalesOrders,
  getSalesOrdersByDateRange,
  getSalesSummaryByDate,
  getSalesSummaryReport,
} from '../api/salesApi';
import { CreateSalesOrderModal } from '../components/sales/CreateSalesOrderModal';
import { EditSalesOrderModal } from '../components/sales/EditSalesOrderModal';
import { RecordSalesPaymentModal } from '../components/sales/RecordSalesPaymentModal';
import {
  SalesOrderStatusBadge,
  SalesPaymentStatusBadge,
  StockDeductedBadge,
} from '../components/sales/SalesBadges';
import {
  SalesLifecycleDialog,
  type SalesLifecycleAction,
} from '../components/sales/SalesLifecycleDialog';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { normalizeApiError } from '../lib/errors';
import { formatCount, formatCurrency, formatDateOnly } from '../lib/format';
import type { Customer } from '../types/customer';
import type { DashboardSalesDTO } from '../types/dashboard';
import {
  SALES_ORDER_STATUSES,
  SALES_ORDER_STATUS_LABELS,
  SALES_PAYMENT_STATUSES,
  SALES_PAYMENT_STATUS_LABELS,
  canCancelSalesOrder,
  canCompleteSalesOrder,
  canConfirmSalesOrder,
  canEditSalesOrder,
  canRecordPayment,
  type SalesOrder,
  type SalesOrderStatus,
  type SalesPaymentStatus,
  type SalesSummaryReport,
} from '../types/sales';

type StatusFilter = 'ALL' | SalesOrderStatus;
type PaymentFilter = 'ALL' | SalesPaymentStatus;
type SortKey = 'date_desc' | 'date_asc' | 'order_desc' | 'total_desc' | 'due_desc';

const PAGE_SIZES = [10, 25, 50] as const;

const selectClasses =
  'h-9.5 rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink transition-colors hover:border-[#b7bfb5] focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

export default function SalesPage() {
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [orders, setOrders] = useState<SalesOrder[]>([]);
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [summaryReport, setSummaryReport] = useState<SalesSummaryReport | null>(null);
  const [dashboardStats, setDashboardStats] = useState<DashboardSalesDTO | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Filters
  const [searchInput, setSearchInput] = useState('');
  const debouncedSearch = useDebouncedValue(searchInput, 200);
  const [customerFilter, setCustomerFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [paymentFilter, setPaymentFilter] = useState<PaymentFilter>('ALL');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [dateError, setDateError] = useState<string | null>(null);

  // Sort & pagination
  const [sortBy, setSortBy] = useState<SortKey>('date_desc');
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState<number>(10);

  // Modals
  const [createOpen, setCreateOpen] = useState(false);
  const [editTarget, setEditTarget] = useState<SalesOrder | null>(null);
  const [paymentTarget, setPaymentTarget] = useState<SalesOrder | null>(null);
  const [lifecycleState, setLifecycleState] = useState<{
    order: SalesOrder | null;
    action: SalesLifecycleAction | null;
  }>({ order: null, action: null });

  const abortRef = useRef<AbortController | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    getActiveCustomers(controller.signal)
      .then((rows) => {
        if (!controller.signal.aborted) setCustomers(rows);
      })
      .catch(() => null);
    return () => controller.abort();
  }, []);

  const fetchSalesData = useCallback(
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
        const hasFullRange = Boolean(startDate && endDate);
        const dateParams =
          startDate || endDate
            ? {
                ...(startDate ? { startDate } : {}),
                ...(endDate ? { endDate } : {}),
              }
            : undefined;

        const [orderRows, summary, dash] = await Promise.all([
          hasFullRange
            ? getSalesOrdersByDateRange(startDate, endDate, controller.signal)
            : getAllSalesOrders(controller.signal),
          hasFullRange
            ? getSalesSummaryByDate(startDate, endDate, controller.signal).catch(() => null)
            : getSalesSummaryReport(controller.signal).catch(() => null),
          getDashboardSales(dateParams, controller.signal).catch(() => null),
        ]);

        if (!controller.signal.aborted) {
          setOrders(orderRows);
          setSummaryReport(summary);
          setDashboardStats(dash);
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
    [startDate, endDate],
  );

  useEffect(() => {
    void fetchSalesData();
    return () => abortRef.current?.abort();
  }, [fetchSalesData]);

  // Derived counts for draft/pending visibility alongside backend summary report
  const statusCounts = useMemo(() => {
    const counts: Record<SalesOrderStatus, number> = {
      DRAFT: 0,
      CONFIRMED: 0,
      PROCESSING: 0,
      COMPLETED: 0,
      CANCELLED: 0,
    };
    for (const o of orders) {
      if (o.orderStatus in counts) counts[o.orderStatus] += 1;
    }
    return counts;
  }, [orders]);

  const recentOrders = useMemo(
    () =>
      [...orders]
        .sort((a, b) => b.orderDate.localeCompare(a.orderDate) || b.id - a.id)
        .slice(0, 5),
    [orders],
  );

  // Filtered & sorted table rows
  const filteredOrders = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase();
    const list = orders.filter((o) => {
      if (customerFilter !== 'ALL' && String(o.customerId) !== customerFilter) return false;
      if (statusFilter !== 'ALL' && o.orderStatus !== statusFilter) return false;
      if (paymentFilter !== 'ALL' && o.paymentStatus !== paymentFilter) return false;
      if (startDate && o.orderDate < startDate) return false;
      if (endDate && o.orderDate > endDate) return false;
      if (q) {
        const hay = `${o.orderNumber} ${o.customerName} ${o.notes ?? ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    return [...list].sort((a, b) => {
      switch (sortBy) {
        case 'date_asc':
          return a.orderDate.localeCompare(b.orderDate) || a.id - b.id;
        case 'order_desc':
          return b.orderNumber.localeCompare(a.orderNumber);
        case 'total_desc':
          return Number(b.totalAmount ?? 0) - Number(a.totalAmount ?? 0);
        case 'due_desc':
          return Number(b.outstandingAmount ?? 0) - Number(a.outstandingAmount ?? 0);
        case 'date_desc':
        default:
          return b.orderDate.localeCompare(a.orderDate) || b.id - a.id;
      }
    });
  }, [orders, debouncedSearch, customerFilter, statusFilter, paymentFilter, startDate, endDate, sortBy]);

  const totalPages = Math.max(1, Math.ceil(filteredOrders.length / pageSize));
  const safePage = Math.min(page, totalPages);
  const paginatedOrders = useMemo(() => {
    const start = (safePage - 1) * pageSize;
    return filteredOrders.slice(start, start + pageSize);
  }, [filteredOrders, safePage, pageSize]);

  const hasActiveFilters = Boolean(
    searchInput.trim() ||
      customerFilter !== 'ALL' ||
      statusFilter !== 'ALL' ||
      paymentFilter !== 'ALL' ||
      startDate ||
      endDate,
  );

  function clearFilters() {
    setSearchInput('');
    setCustomerFilter('ALL');
    setStatusFilter('ALL');
    setPaymentFilter('ALL');
    setStartDate('');
    setEndDate('');
    setDateError(null);
    setPage(1);
  }

  const totalOrdersCount = summaryReport?.totalOrders ?? orders.length;
  const totalRevenue = summaryReport?.totalSalesAmount ?? dashboardStats?.totalSalesAmount ?? 0;
  const totalPaid = summaryReport?.totalPaidAmount ?? dashboardStats?.totalAmountReceived ?? 0;
  const totalOutstanding =
    summaryReport?.totalOutstandingAmount ?? dashboardStats?.totalOutstandingPayments ?? 0;
  const pendingCount = statusCounts.DRAFT + statusCounts.CONFIRMED + statusCounts.PROCESSING;

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">
            Mill Operations
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink">Sales Orders</h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Manage draft orders, stock-deducting confirmations, completions, cancellations, and customer payments.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <Button
            variant="outline"
            size="sm"
            onClick={() => void fetchSalesData({ showSpinner: true })}
            isLoading={refreshing}
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && (
            <Button variant="primary" size="sm" onClick={() => setCreateOpen(true)}>
              <Plus className="h-4 w-4" />
              New Sales Order
            </Button>
          )}
        </div>
      </div>

      {!canWrite && (
        <Alert variant="info" title="Read-only sales access">
          Creating orders, updating drafts, confirming/completing/cancelling orders, and recording
          payments require <strong>ADMIN</strong>, <strong>MANAGER</strong>, or{' '}
          <strong>OPERATOR</strong> permissions.
        </Alert>
      )}

      {/* KPI Dashboard */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Orders
              </p>
              {loading && !summaryReport ? (
                <Skeleton className="mt-2 h-7 w-16" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCount(totalOrdersCount)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                {pendingCount} open · {summaryReport?.completedOrders ?? statusCounts.COMPLETED}{' '}
                completed · {summaryReport?.cancelledOrders ?? statusCounts.CANCELLED} cancelled
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-brand-soft text-brand">
              <ShoppingCart className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Sales Amount
              </p>
              {loading && !summaryReport ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCurrency(totalRevenue)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                {startDate && endDate ? `${startDate} → ${endDate}` : 'From sales summary report'}
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-emerald-200 bg-success-soft text-success">
              <IndianRupee className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Payments Received
              </p>
              {loading && !summaryReport ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-success">
                  {formatCurrency(totalPaid)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                {summaryReport?.partiallyPaidOrders ?? 0} partially paid order(s)
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-info-soft text-info">
              <Wallet className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Outstanding Due
              </p>
              {loading && !summaryReport ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p
                  className={`mt-1.5 tabular-nums text-2xl font-bold ${
                    totalOutstanding > 0 ? 'text-danger' : 'text-success'
                  }`}
                >
                  {formatCurrency(totalOutstanding)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Customer receivables</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-amber-200 bg-warning-soft text-warning">
              <Clock className="h-5 w-5" />
            </div>
          </div>
        </Card>
      </div>

      {/* Status Breakdown + Recent Activity */}
      {!error && (
        <div className="grid gap-5 lg:grid-cols-3">
          <Card className="lg:col-span-2">
            <CardHeader
              title="Order Status Breakdown"
              subtitle="Click any status to filter the order list below."
            />
            <CardBody>
              <div className="grid gap-3 sm:grid-cols-5">
                {SALES_ORDER_STATUSES.map((status) => {
                  const active = statusFilter === status;
                  return (
                    <button
                      key={status}
                      type="button"
                      onClick={() => {
                        setStatusFilter((prev) => (prev === status ? 'ALL' : status));
                        setPage(1);
                      }}
                      className={[
                        'cursor-pointer rounded-xl border p-3 text-left transition-all',
                        active
                          ? 'border-brand bg-brand-soft/60 ring-1 ring-brand/20'
                          : 'border-line bg-surface-subtle hover:border-line-strong hover:bg-white',
                      ].join(' ')}
                    >
                      <p className="text-[11px] font-semibold text-ink-muted uppercase">
                        {SALES_ORDER_STATUS_LABELS[status]}
                      </p>
                      <p className="mt-1.5 tabular-nums text-xl font-bold text-ink">
                        {formatCount(statusCounts[status])}
                      </p>
                    </button>
                  );
                })}
              </div>
            </CardBody>
          </Card>

          <Card>
            <CardHeader title="Recent Sales Activity" subtitle="Latest active orders" />
            <CardBody className="p-0">
              {loading && recentOrders.length === 0 ? (
                <div className="space-y-3 p-5">
                  {Array.from({ length: 4 }).map((_, i) => (
                    <Skeleton key={i} className="h-10 w-full" />
                  ))}
                </div>
              ) : recentOrders.length === 0 ? (
                <div className="px-5 py-8 text-center text-xs text-ink-muted">
                  No sales orders recorded yet.
                </div>
              ) : (
                <div className="divide-y divide-line">
                  {recentOrders.map((o) => (
                    <Link
                      key={o.id}
                      to={`/sales/${o.id}`}
                      className="flex items-center justify-between gap-3 px-5 py-3 transition-colors hover:bg-surface-subtle"
                    >
                      <div className="min-w-0">
                        <p className="font-mono text-xs font-semibold text-ink">{o.orderNumber}</p>
                        <p className="truncate text-[11px] text-ink-muted">
                          {o.customerName} · {formatDateOnly(o.orderDate)}
                        </p>
                      </div>
                      <div className="shrink-0 text-right">
                        <p className="tabular-nums text-xs font-bold text-ink">
                          {formatCurrency(o.totalAmount)}
                        </p>
                        <p className="text-[10px] text-ink-muted">
                          {SALES_ORDER_STATUS_LABELS[o.orderStatus]}
                        </p>
                      </div>
                    </Link>
                  ))}
                </div>
              )}
            </CardBody>
          </Card>
        </div>
      )}

      {/* Main Orders Table */}
      {error ? (
        <Card className="p-6">
          <ErrorState
            title="Could not load sales orders"
            message={error}
            onRetry={() => void fetchSalesData()}
          />
        </Card>
      ) : (
        <Card>
          <div className="space-y-2.5 border-b border-line bg-surface-subtle/60 px-5 py-3.5 sm:px-6">
            <div className="flex flex-wrap items-center gap-2.5">
              <div className="relative min-w-[210px] flex-1">
                <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                <input
                  type="text"
                  placeholder="Search order # or customer…"
                  value={searchInput}
                  onChange={(e) => {
                    setSearchInput(e.target.value);
                    setPage(1);
                  }}
                  className="h-9.5 w-full rounded-lg border border-line-strong bg-white pr-8 pl-9 text-xs text-ink placeholder:text-ink-muted/75 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
                />
                {searchInput && (
                  <button
                    type="button"
                    onClick={() => {
                      setSearchInput('');
                      setPage(1);
                    }}
                    className="absolute top-1/2 right-2.5 -translate-y-1/2 cursor-pointer text-ink-muted hover:text-ink"
                    aria-label="Clear search"
                  >
                    <X className="h-3.5 w-3.5" />
                  </button>
                )}
              </div>

              <select
                aria-label="Filter by customer"
                value={customerFilter}
                onChange={(e) => {
                  setCustomerFilter(e.target.value);
                  setPage(1);
                }}
                className={selectClasses}
              >
                <option value="ALL">All Customers</option>
                {customers.map((c) => (
                  <option key={c.id} value={String(c.id)}>
                    {c.customerName} ({c.customerCode})
                  </option>
                ))}
              </select>

              <select
                aria-label="Filter by order status"
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value as StatusFilter);
                  setPage(1);
                }}
                className={selectClasses}
              >
                <option value="ALL">All Order Statuses</option>
                {SALES_ORDER_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {SALES_ORDER_STATUS_LABELS[s]}
                  </option>
                ))}
              </select>

              <select
                aria-label="Filter by payment status"
                value={paymentFilter}
                onChange={(e) => {
                  setPaymentFilter(e.target.value as PaymentFilter);
                  setPage(1);
                }}
                className={selectClasses}
              >
                <option value="ALL">All Payment Statuses</option>
                {SALES_PAYMENT_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {SALES_PAYMENT_STATUS_LABELS[s]}
                  </option>
                ))}
              </select>

              <input
                type="date"
                aria-label="Start date"
                value={startDate}
                onChange={(e) => {
                  setStartDate(e.target.value);
                  setPage(1);
                }}
                className={selectClasses}
              />
              <input
                type="date"
                aria-label="End date"
                value={endDate}
                onChange={(e) => {
                  setEndDate(e.target.value);
                  setPage(1);
                }}
                className={selectClasses}
              />

              <div className="inline-flex items-center gap-1.5">
                <ArrowDownUp className="h-3.5 w-3.5 text-ink-muted" />
                <select
                  aria-label="Sort orders"
                  value={sortBy}
                  onChange={(e) => setSortBy(e.target.value as SortKey)}
                  className={selectClasses}
                >
                  <option value="date_desc">Date (Newest)</option>
                  <option value="date_asc">Date (Oldest)</option>
                  <option value="order_desc">Order # (High–Low)</option>
                  <option value="total_desc">Total (High–Low)</option>
                  <option value="due_desc">Highest Due</option>
                </select>
              </div>

              {hasActiveFilters && (
                <Button variant="ghost" size="sm" onClick={clearFilters}>
                  Clear
                </Button>
              )}
            </div>

            {dateError && <Alert variant="warning">{dateError}</Alert>}
          </div>

          {loading ? (
            <div className="space-y-3 p-5">
              {Array.from({ length: 6 }).map((_, i) => (
                <Skeleton key={i} className="h-14 w-full" />
              ))}
            </div>
          ) : filteredOrders.length === 0 ? (
            <EmptyState
              icon={ShoppingCart}
              title={hasActiveFilters ? 'No sales orders match filters' : 'No sales orders yet'}
              description={
                hasActiveFilters
                  ? 'Try clearing or widening your search, customer, status, or date filters.'
                  : 'Create your first draft sales order to begin selling mill-owned rice products.'
              }
              action={
                hasActiveFilters ? (
                  <Button variant="outline" size="sm" onClick={clearFilters}>
                    Clear Filters
                  </Button>
                ) : canWrite ? (
                  <Button variant="primary" size="sm" onClick={() => setCreateOpen(true)}>
                    <Plus className="h-4 w-4" />
                    New Sales Order
                  </Button>
                ) : undefined
              }
            />
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="w-full min-w-[980px] border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                      <th className="px-5 py-3">Order #</th>
                      <th className="px-4 py-3">Customer</th>
                      <th className="px-4 py-3">Date</th>
                      <th className="px-4 py-3">Order Status</th>
                      <th className="px-4 py-3">Payment</th>
                      <th className="px-4 py-3 text-right">Total</th>
                      <th className="px-4 py-3 text-right">Outstanding</th>
                      <th className="px-5 py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {paginatedOrders.map((order) => (
                      <tr key={order.id} className="transition-colors hover:bg-surface-subtle/70">
                        <td className="px-5 py-3.5">
                          <Link
                            to={`/sales/${order.id}`}
                            className="font-mono text-xs font-bold text-ink hover:text-brand"
                          >
                            {order.orderNumber}
                          </Link>
                          <div className="mt-1 flex items-center gap-1.5">
                            <span className="text-[11px] text-ink-muted">
                              {order.items?.length ?? 0} item(s)
                            </span>
                            {order.stockDeducted && <StockDeductedBadge deducted />}
                          </div>
                        </td>

                        <td className="px-4 py-3.5">
                          <Link
                            to={`/customers/${order.customerId}`}
                            className="font-semibold text-ink hover:text-brand"
                          >
                            {order.customerName}
                          </Link>
                          <div className="text-[11px] text-ink-muted">{order.customerType}</div>
                        </td>

                        <td className="px-4 py-3.5 text-xs whitespace-nowrap text-ink-secondary">
                          <div className="font-medium text-ink">
                            {formatDateOnly(order.orderDate)}
                          </div>
                          {order.deliveryDate && (
                            <div className="text-[11px] text-ink-muted">
                              Due: {formatDateOnly(order.deliveryDate)}
                            </div>
                          )}
                        </td>

                        <td className="px-4 py-3.5 whitespace-nowrap">
                          <SalesOrderStatusBadge status={order.orderStatus} />
                        </td>

                        <td className="px-4 py-3.5 whitespace-nowrap">
                          <SalesPaymentStatusBadge status={order.paymentStatus} />
                        </td>

                        <td className="px-4 py-3.5 text-right text-xs font-semibold whitespace-nowrap tabular-nums text-ink">
                          {formatCurrency(order.totalAmount)}
                        </td>

                        <td
                          className={`px-4 py-3.5 text-right text-xs font-bold whitespace-nowrap tabular-nums ${
                            Number(order.outstandingAmount ?? 0) > 0
                              ? 'text-danger'
                              : 'text-ink-muted'
                          }`}
                        >
                          {formatCurrency(order.outstandingAmount)}
                        </td>

                        <td className="px-5 py-3.5 whitespace-nowrap">
                          <div className="flex items-center justify-end gap-1">
                            <Link
                              to={`/sales/${order.id}`}
                              className="rounded-lg p-1.5 text-ink-muted transition-colors hover:bg-canvas hover:text-brand"
                              title="View order details"
                            >
                              <Eye className="h-4 w-4" />
                            </Link>
                            {canWrite && canEditSalesOrder(order) && (
                              <button
                                type="button"
                                onClick={() => setEditTarget(order)}
                                className="cursor-pointer rounded-lg p-1.5 text-ink-muted hover:bg-canvas hover:text-ink"
                                title="Edit draft order"
                              >
                                <Pencil className="h-4 w-4" />
                              </button>
                            )}
                            {canWrite && canConfirmSalesOrder(order) && (
                              <button
                                type="button"
                                onClick={() => setLifecycleState({ order, action: 'confirm' })}
                                className="cursor-pointer rounded-lg p-1.5 text-brand hover:bg-brand-soft"
                                title="Confirm order & deduct stock"
                              >
                                <PackageCheck className="h-4 w-4" />
                              </button>
                            )}
                            {canWrite && canCompleteSalesOrder(order) && (
                              <button
                                type="button"
                                onClick={() => setLifecycleState({ order, action: 'complete' })}
                                className="cursor-pointer rounded-lg p-1.5 text-success hover:bg-success-soft"
                                title="Complete order"
                              >
                                <CheckCircle2 className="h-4 w-4" />
                              </button>
                            )}
                            {canWrite && canRecordPayment(order) && (
                              <button
                                type="button"
                                onClick={() => setPaymentTarget(order)}
                                className="cursor-pointer rounded-lg p-1.5 text-info hover:bg-info-soft"
                                title="Record payment"
                              >
                                <Wallet className="h-4 w-4" />
                              </button>
                            )}
                            {canWrite && canCancelSalesOrder(order) && (
                              <button
                                type="button"
                                onClick={() => setLifecycleState({ order, action: 'cancel' })}
                                className="cursor-pointer rounded-lg p-1.5 text-ink-muted hover:bg-danger-soft hover:text-danger"
                                title="Cancel order"
                              >
                                <Ban className="h-4 w-4" />
                              </button>
                            )}
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {/* Pagination */}
              <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line bg-surface-subtle/50 px-5 py-3 text-xs text-ink-muted sm:px-6">
                <div className="flex items-center gap-2">
                  <span>
                    Showing{' '}
                    <strong className="tabular-nums text-ink">
                      {(safePage - 1) * pageSize + 1}–
                      {Math.min(safePage * pageSize, filteredOrders.length)}
                    </strong>{' '}
                    of <strong className="tabular-nums text-ink">{filteredOrders.length}</strong>
                  </span>
                  <select
                    aria-label="Rows per page"
                    value={pageSize}
                    onChange={(e) => {
                      setPageSize(Number(e.target.value));
                      setPage(1);
                    }}
                    className="h-7.5 rounded-md border border-line-strong bg-white px-2 text-xs text-ink"
                  >
                    {PAGE_SIZES.map((s) => (
                      <option key={s} value={s}>
                        {s} / page
                      </option>
                    ))}
                  </select>
                </div>

                <div className="flex items-center gap-1.5">
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={safePage <= 1}
                    onClick={() => setPage((p) => Math.max(1, p - 1))}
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
                    disabled={safePage >= totalPages}
                    onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                  >
                    Next
                    <ChevronRight className="h-3.5 w-3.5" />
                  </Button>
                </div>
              </div>
            </>
          )}
        </Card>
      )}

      {/* Modals */}
      <CreateSalesOrderModal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onCreated={(created) => {
          setCreateOpen(false);
          showToast({
            title: 'Draft sales order created',
            description: `${created.orderNumber} · ${formatCurrency(created.totalAmount)}`,
            variant: 'success',
          });
          void fetchSalesData({ showSpinner: true });
        }}
      />

      <EditSalesOrderModal
        open={Boolean(editTarget)}
        order={editTarget}
        onClose={() => setEditTarget(null)}
        onUpdated={(updated) => {
          setEditTarget(null);
          showToast({
            title: 'Draft order updated',
            description: `${updated.orderNumber} saved.`,
            variant: 'success',
          });
          void fetchSalesData({ showSpinner: true });
        }}
      />

      <RecordSalesPaymentModal
        open={Boolean(paymentTarget)}
        order={paymentTarget}
        onClose={() => setPaymentTarget(null)}
        onRecorded={(updated, paid) => {
          setPaymentTarget(null);
          showToast({
            title: 'Payment recorded',
            description: `${formatCurrency(paid)} applied to ${updated.orderNumber}. Remaining: ${formatCurrency(updated.outstandingAmount)}`,
            variant: 'success',
          });
          void fetchSalesData({ showSpinner: true });
        }}
      />

      <SalesLifecycleDialog
        order={lifecycleState.order}
        action={lifecycleState.action}
        onClose={() => setLifecycleState({ order: null, action: null })}
        onCompleted={(updated, action) => {
          setLifecycleState({ order: null, action: null });
          const verb =
            action === 'confirm'
              ? 'confirmed (stock deducted)'
              : action === 'complete'
                ? 'marked completed'
                : 'cancelled';
          showToast({
            title: `Order ${verb}`,
            description: `${updated.orderNumber} · Status: ${SALES_ORDER_STATUS_LABELS[updated.orderStatus]}`,
            variant: action === 'cancel' ? 'info' : 'success',
          });
          void fetchSalesData({ showSpinner: true });
        }}
      />
    </div>
  );
}
