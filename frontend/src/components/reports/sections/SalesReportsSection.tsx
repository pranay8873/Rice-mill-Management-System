import { useCallback, useEffect, useRef, useState } from 'react';
import axios from 'axios';
import {
  CheckCircle2,
  Clock,
  IndianRupee,
  ShoppingCart,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { getDashboardSales } from '../../../api/dashboardApi';
import {
  getSalesOutstandingReport,
  getSalesPaymentStatusReport,
  getSalesSummaryByDateReportNullSafe,
  getSalesSummaryReportNullSafe,
} from '../../../api/reportsApi';
import { SalesOrderStatusBadge, SalesPaymentStatusBadge } from '../../sales/SalesBadges';
import { Alert } from '../../ui/Alert';
import { Card, CardBody, CardHeader } from '../../ui/Card';
import { ErrorState } from '../../ui/States';
import { normalizeApiError } from '../../../lib/errors';
import { formatCount, formatCurrency } from '../../../lib/format';
import type { DashboardSalesDTO } from '../../../types/dashboard';
import type {
  ReportDateRange,
  SalesOutstandingRow,
  SalesPaymentStatusRow,
  SalesSummaryReportDTO,
} from '../../../types/reports';
import { HorizontalBarChart } from '../ReportCharts';
import { ReportDataTable, type ReportColumn } from '../ReportDataTable';
import { ReportPlaceholderCard } from '../ReportPlaceholderCard';
import { ReportSummaryCard } from '../ReportSummaryCard';

interface SalesReportsSectionProps {
  dateRange: ReportDateRange;
  refreshTick: number;
  onLoadingChange?: (loading: boolean) => void;
}

export function SalesReportsSection({
  dateRange,
  refreshTick,
  onLoadingChange,
}: SalesReportsSectionProps) {
  const [summary, setSummary] = useState<SalesSummaryReportDTO | null>(null);
  const [summaryLoading, setSummaryLoading] = useState(true);
  const [summaryError, setSummaryError] = useState<string | null>(null);

  const [dashSales, setDashSales] = useState<DashboardSalesDTO | null>(null);
  const [dashSalesError, setDashSalesError] = useState<string | null>(null);

  const [outstanding, setOutstanding] = useState<SalesOutstandingRow[]>([]);
  const [outstandingLoading, setOutstandingLoading] = useState(true);
  const [outstandingError, setOutstandingError] = useState<string | null>(null);

  const [paymentStatus, setPaymentStatus] = useState<SalesPaymentStatusRow[]>([]);
  const [paymentStatusLoading, setPaymentStatusLoading] = useState(true);
  const [paymentStatusError, setPaymentStatusError] = useState<string | null>(null);

  const abortRef = useRef<AbortController | null>(null);
  const hasFullDateRange = Boolean(dateRange.startDate && dateRange.endDate);

  const loadData = useCallback(async () => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    const { signal } = controller;

    setSummaryLoading(true);
    setSummaryError(null);
    setDashSalesError(null);
    setOutstandingLoading(true);
    setOutstandingError(null);
    setPaymentStatusLoading(true);
    setPaymentStatusError(null);

    await Promise.allSettled([
      (hasFullDateRange
        ? getSalesSummaryByDateReportNullSafe(dateRange.startDate!, dateRange.endDate!, signal)
        : getSalesSummaryReportNullSafe(signal)
      )
        .then((d) => {
          if (!signal.aborted) {
            setSummary(d);
            setSummaryLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setSummary(null);
          setSummaryError(normalizeApiError(err).message);
          setSummaryLoading(false);
        }),

      getDashboardSales(dateRange, signal)
        .then((d) => {
          if (!signal.aborted) {
            setDashSales(d);
            setDashSalesError(null);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setDashSales(null);
          setDashSalesError(normalizeApiError(err).message);
        }),

      getSalesOutstandingReport(signal)
        .then((d) => {
          if (!signal.aborted) {
            setOutstanding(d);
            setOutstandingLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setOutstanding([]);
          setOutstandingError(normalizeApiError(err).message);
          setOutstandingLoading(false);
        }),

      getSalesPaymentStatusReport(signal)
        .then((d) => {
          if (!signal.aborted) {
            setPaymentStatus(d);
            setPaymentStatusLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setPaymentStatus([]);
          setPaymentStatusError(normalizeApiError(err).message);
          setPaymentStatusLoading(false);
        }),
    ]);
  }, [dateRange, hasFullDateRange]);

  useEffect(() => {
    void loadData();
    return () => abortRef.current?.abort();
  }, [loadData, refreshTick]);

  useEffect(() => {
    onLoadingChange?.(summaryLoading || outstandingLoading || paymentStatusLoading);
  }, [summaryLoading, outstandingLoading, paymentStatusLoading, onLoadingChange]);

  const outstandingColumns: ReportColumn<SalesOutstandingRow>[] = [
    {
      key: 'orderNumber',
      header: 'Order Number',
      sortValue: (r) => r.orderNumber,
      render: (r) => (
        <Link
          to={`/sales/${r.id}`}
          className="font-mono text-[11px] font-semibold text-brand hover:underline"
        >
          {r.orderNumber ?? `#${r.id}`}
        </Link>
      ),
    },
    {
      key: 'total',
      header: 'Total Amount',
      align: 'right',
      sortValue: (r) => r.totalAmount,
      render: (r) => <span className="tabular-nums">{formatCurrency(r.totalAmount)}</span>,
    },
    {
      key: 'paid',
      header: 'Paid Amount',
      align: 'right',
      sortValue: (r) => r.paidAmount,
      render: (r) => <span className="tabular-nums text-success">{formatCurrency(r.paidAmount)}</span>,
    },
    {
      key: 'outstanding',
      header: 'Outstanding',
      align: 'right',
      sortValue: (r) => r.outstandingAmount,
      render: (r) => (
        <span className="tabular-nums font-semibold text-danger">
          {formatCurrency(r.outstandingAmount)}
        </span>
      ),
    },
    {
      key: 'paymentStatus',
      header: 'Payment Status',
      align: 'center',
      sortValue: (r) => r.paymentStatus,
      render: (r) =>
        r.paymentStatus === 'PAID' ||
        r.paymentStatus === 'PARTIALLY_PAID' ||
        r.paymentStatus === 'UNPAID' ? (
          <SalesPaymentStatusBadge status={r.paymentStatus} />
        ) : (
          <span className="text-ink-muted">{r.paymentStatus ?? '—'}</span>
        ),
    },
  ];

  const paymentStatusColumns: ReportColumn<SalesPaymentStatusRow>[] = [
    {
      key: 'orderNumber',
      header: 'Order Number',
      sortValue: (r) => r.orderNumber,
      render: (r) => (
        <Link
          to={`/sales/${r.id}`}
          className="font-mono text-[11px] font-semibold text-brand hover:underline"
        >
          {r.orderNumber ?? `#${r.id}`}
        </Link>
      ),
    },
    {
      key: 'orderStatus',
      header: 'Order Status',
      align: 'center',
      sortValue: (r) => r.orderStatus,
      render: (r) =>
        r.orderStatus === 'DRAFT' ||
        r.orderStatus === 'CONFIRMED' ||
        r.orderStatus === 'PROCESSING' ||
        r.orderStatus === 'COMPLETED' ||
        r.orderStatus === 'CANCELLED' ? (
          <SalesOrderStatusBadge status={r.orderStatus} />
        ) : (
          <span className="text-ink-muted">{r.orderStatus ?? '—'}</span>
        ),
    },
    {
      key: 'paymentStatus',
      header: 'Payment Status',
      align: 'center',
      sortValue: (r) => r.paymentStatus,
      render: (r) =>
        r.paymentStatus === 'PAID' ||
        r.paymentStatus === 'PARTIALLY_PAID' ||
        r.paymentStatus === 'UNPAID' ? (
          <SalesPaymentStatusBadge status={r.paymentStatus} />
        ) : (
          <span className="text-ink-muted">{r.paymentStatus ?? '—'}</span>
        ),
    },
    {
      key: 'total',
      header: 'Total',
      align: 'right',
      sortValue: (r) => r.totalAmount,
      render: (r) => <span className="tabular-nums">{formatCurrency(r.totalAmount)}</span>,
    },
    {
      key: 'paid',
      header: 'Paid',
      align: 'right',
      sortValue: (r) => r.paidAmount,
      render: (r) => <span className="tabular-nums text-success">{formatCurrency(r.paidAmount)}</span>,
    },
    {
      key: 'outstanding',
      header: 'Outstanding',
      align: 'right',
      sortValue: (r) => r.outstandingAmount,
      render: (r) => (
        <span className="tabular-nums font-semibold">
          {formatCurrency(r.outstandingAmount)}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      {/* KPI Cards */}
      {summaryError ? (
        <Card>
          <ErrorState title="Could not load sales summary" message={summaryError} onRetry={loadData} />
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <ReportSummaryCard
            label="Total Sales Orders"
            value={formatCount(summary?.totalOrders)}
            subtext={`Confirmed: ${formatCount(summary?.confirmedOrders)} · Completed: ${formatCount(summary?.completedOrders)}`}
            icon={ShoppingCart}
            accent="brand"
            loading={summaryLoading}
          />
          <ReportSummaryCard
            label="Total Sales Amount"
            value={formatCurrency(summary?.totalSalesAmount)}
            subtext="Excludes draft & cancelled orders (backend)"
            icon={IndianRupee}
            accent="success"
            loading={summaryLoading}
          />
          <ReportSummaryCard
            label="Amount Collected"
            value={formatCurrency(summary?.totalPaidAmount)}
            subtext={`Partially paid orders: ${formatCount(summary?.partiallyPaidOrders)}`}
            icon={CheckCircle2}
            accent="info"
            loading={summaryLoading}
          />
          <ReportSummaryCard
            label="Outstanding Receivables"
            value={formatCurrency(summary?.totalOutstandingAmount)}
            subtext={`Cancelled orders: ${formatCount(summary?.cancelledOrders)}`}
            icon={Clock}
            accent="warning"
            loading={summaryLoading}
          />
        </div>
      )}

      {/* Charts */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <Card className="print:break-inside-avoid print:shadow-none">
          <CardHeader
            title="Sales Revenue vs Collections"
            subtitle={
              hasFullDateRange
                ? 'Source: /api/v1/reports/sales/summary-by-date'
                : 'Source: /api/v1/reports/sales/summary'
            }
          />
          <CardBody>
            <HorizontalBarChart
              data={[
                { label: 'Total Sales Amount', value: summary?.totalSalesAmount ?? null, color: '#154c3b' },
                { label: 'Paid / Collected', value: summary?.totalPaidAmount ?? null, color: '#166534' },
                { label: 'Outstanding', value: summary?.totalOutstandingAmount ?? null, color: '#b67a21' },
              ]}
              valueFormatter={(v) => formatCurrency(v)}
            />
          </CardBody>
        </Card>

        <Card className="print:break-inside-avoid print:shadow-none">
          <CardHeader
            title="Order Status Breakdown"
            subtitle="Backend order counts from SalesSummaryDTO"
          />
          <CardBody>
            <HorizontalBarChart
              data={[
                { label: 'Confirmed', value: summary?.confirmedOrders ?? null, color: '#155e75' },
                { label: 'Completed', value: summary?.completedOrders ?? null, color: '#166534' },
                { label: 'Partially Paid', value: summary?.partiallyPaidOrders ?? null, color: '#b67a21' },
                { label: 'Cancelled', value: summary?.cancelledOrders ?? null, color: '#991b1b' },
              ]}
              valueFormatter={(v) => `${formatCount(v)} orders`}
            />
          </CardBody>
        </Card>
      </div>

      {/* Missing API Placeholders for Customer-wise & Product-wise Sales */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <ReportPlaceholderCard
          title="Customer-wise Sales Report"
          description="Structured sales totals, order counts, payments received, and outstanding balance grouped by customer."
          missingEndpoint="GET /api/v1/reports/sales/by-customer?startDate&endDate"
          reason="The backend does not expose a structured customer-wise sales aggregation report endpoint."
          relatedNote={
            dashSalesError
              ? `Could not load customer summary from /api/v1/dashboard/sales: ${dashSalesError}`
              : dashSales?.salesByCustomer
                ? `Backend dashboard text summary: ${dashSales.salesByCustomer}`
                : 'No customer-wise summary text was returned by /api/v1/dashboard/sales for this range.'
          }
        />
        <ReportPlaceholderCard
          title="Product-wise Sales Report"
          description="Quantities sold, average selling price, discounts, taxes, and revenue grouped by inventory item / rice grade."
          missingEndpoint="GET /api/v1/reports/sales/by-product?startDate&endDate"
          reason="No backend endpoint currently aggregates SalesOrderItem lines by product or inventory item."
        />
      </div>

      {/* Outstanding Customer Payments */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Outstanding Customer Payments"
          subtitle="Source: GET /api/v1/reports/sales/outstanding (all active orders with outstandingAmount > 0)"
        />
        <div className="border-b border-line px-5 py-3">
          <Alert variant="info" title="Backend tuple scope note">
            This endpoint does not filter by date range and returns order tuples without customer
            name or order date. Click an order number to open full customer and line-item details.
          </Alert>
        </div>
        <ReportDataTable
          rows={outstanding}
          columns={outstandingColumns}
          rowKey={(r) => r.id}
          loading={outstandingLoading}
          error={outstandingError}
          onRetry={loadData}
          emptyTitle="No outstanding orders"
          emptyDescription="All active sales orders currently have zero outstanding balance."
          searchPlaceholder="Search order number or status…"
          searchPredicate={(r, q) =>
            (r.orderNumber ?? '').toLowerCase().includes(q) ||
            (r.paymentStatus ?? '').toLowerCase().includes(q)
          }
          defaultSortKey="outstanding"
          defaultSortDir="desc"
        />
      </Card>

      {/* Order Payment Status Report */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="All Active Orders — Payment Status"
          subtitle="Source: GET /api/v1/reports/sales/payment-status"
        />
        <div className="border-b border-line px-5 py-3">
          <Alert variant="info" title="Backend scope note">
            This endpoint does not filter by date range and returns all active orders (including
            draft and cancelled orders).
          </Alert>
        </div>
        <ReportDataTable
          rows={paymentStatus}
          columns={paymentStatusColumns}
          rowKey={(r) => r.id}
          loading={paymentStatusLoading}
          error={paymentStatusError}
          onRetry={loadData}
          emptyTitle="No sales orders found"
          emptyDescription="No active sales orders were returned by the backend."
          searchPlaceholder="Search order number or status…"
          searchPredicate={(r, q) =>
            (r.orderNumber ?? '').toLowerCase().includes(q) ||
            (r.orderStatus ?? '').toLowerCase().includes(q) ||
            (r.paymentStatus ?? '').toLowerCase().includes(q)
          }
          defaultSortKey="orderNumber"
          defaultSortDir="desc"
        />
      </Card>
    </div>
  );
}
