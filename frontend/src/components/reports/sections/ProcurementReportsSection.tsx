import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  IndianRupee,
  Scale,
  Wheat,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { getDashboardProcurement } from '../../../api/dashboardApi';
import {
  getAllProcurements,
  getProcurementsByDateRange,
} from '../../../api/procurementApi';
import { getFarmerProcurementsByDateRangeReport } from '../../../api/reportsApi';
import { PaymentStatusBadge } from '../../procurements/PaymentStatusBadge';
import { Alert } from '../../ui/Alert';
import { Card, CardBody, CardHeader } from '../../ui/Card';
import { ErrorState } from '../../ui/States';
import { normalizeApiError } from '../../../lib/errors';
import {
  formatCount,
  formatCurrency,
  formatDateOnly,
  formatWeight,
} from '../../../lib/format';
import type { DashboardProcurementDTO } from '../../../types/dashboard';
import type { Procurement } from '../../../types/procurement';
import type { FarmerProcurementReportDTO, ReportDateRange } from '../../../types/reports';
import { HorizontalBarChart } from '../ReportCharts';
import { ReportDataTable, type ReportColumn } from '../ReportDataTable';
import { ReportPlaceholderCard } from '../ReportPlaceholderCard';
import { ReportSummaryCard } from '../ReportSummaryCard';

interface ProcurementReportsSectionProps {
  dateRange: ReportDateRange;
  refreshTick: number;
  onLoadingChange?: (loading: boolean) => void;
}

export function ProcurementReportsSection({
  dateRange,
  refreshTick,
  onLoadingChange,
}: ProcurementReportsSectionProps) {
  const [summary, setSummary] = useState<DashboardProcurementDTO | null>(null);
  const [summaryLoading, setSummaryLoading] = useState(true);
  const [summaryError, setSummaryError] = useState<string | null>(null);

  const [procurements, setProcurements] = useState<Procurement[]>([]);
  const [procLoading, setProcLoading] = useState(true);
  const [procError, setProcError] = useState<string | null>(null);

  const [farmerRows, setFarmerRows] = useState<FarmerProcurementReportDTO[]>([]);
  const [farmerReportLoading, setFarmerReportLoading] = useState(false);
  const [farmerReportError, setFarmerReportError] = useState<string | null>(null);

  const abortRef = useRef<AbortController | null>(null);
  const hasFullDateRange = Boolean(dateRange.startDate && dateRange.endDate);

  const loadData = useCallback(async () => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    const { signal } = controller;

    setSummaryLoading(true);
    setSummaryError(null);
    setProcLoading(true);
    setProcError(null);

    if (hasFullDateRange) {
      setFarmerReportLoading(true);
      setFarmerReportError(null);
    } else {
      setFarmerRows([]);
      setFarmerReportLoading(false);
      setFarmerReportError(null);
    }

    const tasks: Promise<unknown>[] = [
      getDashboardProcurement(dateRange, signal)
        .then((data) => {
          if (!signal.aborted) {
            setSummary(data);
            setSummaryLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setSummary(null);
          setSummaryError(normalizeApiError(err).message);
          setSummaryLoading(false);
        }),

      (hasFullDateRange
        ? getProcurementsByDateRange(dateRange.startDate!, dateRange.endDate!, signal)
        : getAllProcurements(signal)
      )
        .then((data) => {
          if (!signal.aborted) {
            setProcurements(data);
            setProcLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setProcurements([]);
          setProcError(normalizeApiError(err).message);
          setProcLoading(false);
        }),
    ];

    if (hasFullDateRange) {
      tasks.push(
        getFarmerProcurementsByDateRangeReport(dateRange.startDate!, dateRange.endDate!, signal)
          .then((data) => {
            if (!signal.aborted) {
              setFarmerRows(data);
              setFarmerReportLoading(false);
            }
          })
          .catch((err) => {
            if (axios.isCancel(err) || signal.aborted) return;
            setFarmerRows([]);
            setFarmerReportError(normalizeApiError(err).message);
            setFarmerReportLoading(false);
          }),
      );
    }

    await Promise.allSettled(tasks);
  }, [dateRange, hasFullDateRange]);

  useEffect(() => {
    void loadData();
    return () => abortRef.current?.abort();
  }, [loadData, refreshTick]);

  useEffect(() => {
    onLoadingChange?.(summaryLoading || procLoading || farmerReportLoading);
  }, [summaryLoading, procLoading, farmerReportLoading, onLoadingChange]);

  const pendingProcurements = useMemo(
    () => procurements.filter((p) => p.paymentStatus !== 'PAID' && (p.balanceAmount ?? 0) > 0),
    [procurements],
  );

  const pendingColumns: ReportColumn<Procurement>[] = [
    {
      key: 'code',
      header: 'Code',
      sortValue: (r) => r.procurementCode,
      render: (r) => (
        <Link
          to={`/procurements/${r.id}`}
          className="font-mono text-[11px] font-semibold text-brand hover:underline"
        >
          {r.procurementCode}
        </Link>
      ),
    },
    {
      key: 'date',
      header: 'Date',
      sortValue: (r) => r.procurementDate,
      render: (r) => <span className="whitespace-nowrap">{formatDateOnly(r.procurementDate)}</span>,
    },
    {
      key: 'farmer',
      header: 'Farmer',
      sortValue: (r) => r.farmerName,
      render: (r) => (
        <Link to={`/farmers/${r.farmerId}`} className="font-medium text-ink hover:text-brand">
          {r.farmerName}
        </Link>
      ),
    },
    {
      key: 'variety',
      header: 'Variety',
      sortValue: (r) => r.paddyVariety,
      render: (r) => r.paddyVariety || '—',
    },
    {
      key: 'netWeight',
      header: 'Net Weight',
      align: 'right',
      sortValue: (r) => r.netWeight,
      render: (r) => <span className="tabular-nums">{formatWeight(r.netWeight)}</span>,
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
      key: 'balance',
      header: 'Balance Due',
      align: 'right',
      sortValue: (r) => r.balanceAmount,
      render: (r) => (
        <span className="tabular-nums font-semibold text-danger">
          {formatCurrency(r.balanceAmount)}
        </span>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      align: 'center',
      sortValue: (r) => r.paymentStatus,
      render: (r) => <PaymentStatusBadge status={r.paymentStatus} />,
    },
  ];

  const farmerReportColumns: ReportColumn<FarmerProcurementReportDTO>[] = [
    {
      key: 'farmer',
      header: 'Farmer',
      sortValue: (r) => r.farmerName,
      render: (r) =>
        r.farmerId !== null ? (
          <Link to={`/farmers/${r.farmerId}`} className="font-medium text-brand hover:underline">
            {r.farmerName ?? '—'}
          </Link>
        ) : (
          r.farmerName ?? '—'
        ),
    },
    {
      key: 'count',
      header: 'Lots',
      align: 'right',
      sortValue: (r) => r.procurementCount,
      render: (r) => <span className="tabular-nums">{formatCount(r.procurementCount)}</span>,
    },
    {
      key: 'netWeight',
      header: 'Net Weight',
      align: 'right',
      sortValue: (r) => r.totalNetWeight,
      render: (r) => <span className="tabular-nums">{formatWeight(r.totalNetWeight)}</span>,
    },
    {
      key: 'amount',
      header: 'Amount',
      align: 'right',
      sortValue: (r) => r.totalAmount,
      render: (r) => <span className="tabular-nums">{formatCurrency(r.totalAmount)}</span>,
    },
    {
      key: 'paid',
      header: 'Paid',
      align: 'right',
      sortValue: (r) => r.totalPaidAmount,
      render: (r) => <span className="tabular-nums text-success">{formatCurrency(r.totalPaidAmount)}</span>,
    },
    {
      key: 'balance',
      header: 'Balance',
      align: 'right',
      sortValue: (r) => r.totalBalanceAmount,
      render: (r) => <span className="tabular-nums font-semibold">{formatCurrency(r.totalBalanceAmount)}</span>,
    },
    {
      key: 'status',
      header: 'Status',
      align: 'center',
      sortValue: (r) => r.paymentStatus,
      render: (r) =>
        r.paymentStatus === 'PAID' ||
        r.paymentStatus === 'PARTIALLY_PAID' ||
        r.paymentStatus === 'UNPAID' ? (
          <PaymentStatusBadge status={r.paymentStatus} />
        ) : (
          <span className="text-ink-muted">{r.paymentStatus ?? '—'}</span>
        ),
    },
  ];

  return (
    <div className="space-y-6">
      {/* KPI Summary Cards */}
      {summaryError ? (
        <Card>
          <ErrorState title="Could not load procurement summary" message={summaryError} onRetry={loadData} />
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <ReportSummaryCard
            label="Total Procurements"
            value={formatCount(summary?.procurementCount)}
            subtext="Source: /api/v1/dashboard/procurement"
            icon={Wheat}
            accent="grain"
            loading={summaryLoading}
          />
          <ReportSummaryCard
            label="Total Paddy Quantity"
            value={formatWeight(summary?.totalQuantity)}
            subtext="Net paddy weight recorded"
            icon={Scale}
            accent="brand"
            loading={summaryLoading}
          />
          <ReportSummaryCard
            label="Total Procurement Value"
            value={formatCurrency(summary?.totalAmount)}
            subtext={`Paid: ${formatCurrency(summary?.totalPaidAmount)}`}
            icon={IndianRupee}
            accent="success"
            loading={summaryLoading}
          />
          <ReportSummaryCard
            label="Pending Payables"
            value={formatCurrency(summary?.totalOutstanding)}
            subtext="Outstanding farmer procurement dues"
            icon={Clock}
            accent="warning"
            loading={summaryLoading}
          />
        </div>
      )}

      {/* Payment Breakdown Chart & Backend Variety Note */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <Card className="print:break-inside-avoid print:shadow-none">
          <CardHeader
            title="Procurement Value vs Payments"
            subtitle="Backend-calculated totals from /api/v1/dashboard/procurement"
          />
          <CardBody>
            <HorizontalBarChart
              data={[
                { label: 'Total Procurement Value', value: summary?.totalAmount ?? null, color: '#154c3b' },
                { label: 'Amount Paid to Farmers', value: summary?.totalPaidAmount ?? null, color: '#166534' },
                { label: 'Outstanding Balance', value: summary?.totalOutstanding ?? null, color: '#b67a21' },
              ]}
              valueFormatter={(v) => formatCurrency(v)}
            />
          </CardBody>
        </Card>

        <Card className="print:break-inside-avoid print:shadow-none">
          <CardHeader
            title="Paddy Variety Summary (Backend Text)"
            subtitle="Raw summary string returned by /api/v1/dashboard/procurement"
          />
          <CardBody className="space-y-3">
            {summary?.paddyVarietySummary ? (
              <div className="rounded-xl border border-line bg-surface-subtle p-4 text-xs leading-relaxed text-ink">
                {summary.paddyVarietySummary}
              </div>
            ) : (
              <p className="text-xs text-ink-muted">
                No variety summary text was returned by the backend for the selected period.
              </p>
            )}
            <Alert variant="info" title="Structured variety breakdown unavailable">
              The backend currently returns only a text summary for varieties. A structured
              variety-wise procurement report endpoint has not yet been implemented.
            </Alert>
          </CardBody>
        </Card>
      </div>

      {/* Farmer-wise Procurement Report Endpoint */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Farmer Procurement Report (Date Range)"
          subtitle="GET /api/v1/reports/farmer-procurement/by-date-range — returns one row per procurement lot (not aggregated per farmer)"
        />
        {!hasFullDateRange ? (
          <CardBody>
            <Alert variant="info" title="Select a date range to query this report">
              The backend endpoint <code className="font-mono">/api/v1/reports/farmer-procurement/by-date-range</code>{' '}
              requires both <strong>startDate</strong> and <strong>endDate</strong>. Choose Last 7 Days,
              Last 30 Days, This Month, This Quarter, or a Custom Range above to load records.
            </Alert>
          </CardBody>
        ) : (
          <ReportDataTable
            rows={farmerRows}
            columns={farmerReportColumns}
            rowKey={(r, i) => `${r.farmerId ?? 'f'}-${i}`}
            loading={farmerReportLoading}
            error={farmerReportError}
            onRetry={loadData}
            emptyTitle="No procurements in selected range"
            emptyDescription="No active procurement records matched the chosen start and end dates."
            searchPlaceholder="Search farmer or status…"
            searchPredicate={(r, q) =>
              (r.farmerName ?? '').toLowerCase().includes(q) ||
              (r.paymentStatus ?? '').toLowerCase().includes(q)
            }
          />
        )}
      </Card>

      {/* Missing API Placeholder: Structured Paddy Variety-wise Procurement */}
      <ReportPlaceholderCard
        title="Paddy Variety-wise Procurement Report"
        description="Structured breakdown of total lots, net weight, average price/kg, total amount, and share by paddy variety."
        missingEndpoint="GET /api/v1/reports/procurement/by-variety?startDate&endDate"
        reason="No backend report endpoint currently returns structured variety-wise aggregations. The frontend does not aggregate or fabricate financial totals from raw operational lists."
        relatedNote="The unstructured paddyVarietySummary text returned by /api/v1/dashboard/procurement is shown above."
      />

      {/* Pending Procurement Payments */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Pending Procurement Payments"
          subtitle={`Active unpaid and partially paid procurement records (${formatCount(pendingProcurements.length)} shown) · Source: /api/v1/procurements${hasFullDateRange ? '/date-range' : ''}`}
          action={
            pendingProcurements.length > 0 ? (
              <span className="inline-flex items-center gap-1 rounded-full border border-amber-200 bg-warning-soft px-2.5 py-0.5 text-[11px] font-semibold text-warning">
                <AlertCircle className="h-3 w-3" />
                {pendingProcurements.length} pending
              </span>
            ) : !procLoading && !procError ? (
              <span className="inline-flex items-center gap-1 rounded-full border border-emerald-200 bg-success-soft px-2.5 py-0.5 text-[11px] font-semibold text-success">
                <CheckCircle2 className="h-3 w-3" />
                All settled
              </span>
            ) : null
          }
        />
        <ReportDataTable
          rows={pendingProcurements}
          columns={pendingColumns}
          rowKey={(r) => r.id}
          loading={procLoading}
          error={procError}
          onRetry={loadData}
          emptyTitle="No pending procurement payments"
          emptyDescription="All retrieved procurement lots in this period are fully paid."
          searchPlaceholder="Search code, farmer, or variety…"
          searchPredicate={(r, q) =>
            r.procurementCode.toLowerCase().includes(q) ||
            r.farmerName.toLowerCase().includes(q) ||
            (r.paddyVariety ?? '').toLowerCase().includes(q)
          }
          defaultSortKey="balance"
          defaultSortDir="desc"
        />
      </Card>
    </div>
  );
}
