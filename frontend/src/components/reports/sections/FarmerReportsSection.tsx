import { useCallback, useEffect, useRef, useState } from 'react';
import axios from 'axios';
import {
  Clock,
  IndianRupee,
  Scale,
  Tractor,
  Wheat,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { getAllFarmers } from '../../../api/farmerApi';
import { getProcurementsByFarmer } from '../../../api/procurementApi';
import {
  getAccountsPayableReportNullSafe,
  getFarmerProcurementSummaryReport,
} from '../../../api/reportsApi';
import { PaymentStatusBadge } from '../../procurements/PaymentStatusBadge';
import { Alert } from '../../ui/Alert';
import { Card, CardBody, CardHeader } from '../../ui/Card';
import { EmptyState, ErrorState } from '../../ui/States';
import { useAuth } from '../../../context/AuthContext';
import { normalizeApiError } from '../../../lib/errors';
import {
  formatCount,
  formatCurrency,
  formatDateOnly,
  formatWeight,
} from '../../../lib/format';
import type { Farmer } from '../../../types/farmer';
import type { Procurement } from '../../../types/procurement';
import type { FarmerProcurementReportDTO, ReportDateRange } from '../../../types/reports';
import { ReportDataTable, type ReportColumn } from '../ReportDataTable';
import { ReportPlaceholderCard } from '../ReportPlaceholderCard';
import { ReportSummaryCard } from '../ReportSummaryCard';

interface FarmerReportsSectionProps {
  dateRange: ReportDateRange;
  refreshTick: number;
  onLoadingChange?: (loading: boolean) => void;
}

export function FarmerReportsSection({
  dateRange,
  refreshTick,
  onLoadingChange,
}: FarmerReportsSectionProps) {
  const { hasAnyRole } = useAuth();
  const canViewFinancePayables = hasAnyRole(['ADMIN', 'MANAGER', 'ACCOUNTANT']);

  const [farmers, setFarmers] = useState<Farmer[]>([]);
  const [farmersLoading, setFarmersLoading] = useState(true);
  const [farmersError, setFarmersError] = useState<string | null>(null);

  const [selectedFarmerId, setSelectedFarmerId] = useState<string>('');
  const [farmerSummary, setFarmerSummary] = useState<FarmerProcurementReportDTO | null>(null);
  const [summaryLoading, setSummaryLoading] = useState(false);
  const [summaryError, setSummaryError] = useState<string | null>(null);

  const [history, setHistory] = useState<Procurement[]>([]);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [historyError, setHistoryError] = useState<string | null>(null);

  const [totalPayables, setTotalPayables] = useState<number | null>(null);
  const [payablesLoading, setPayablesLoading] = useState(true);
  const [payablesError, setPayablesError] = useState<string | null>(null);

  const baseAbortRef = useRef<AbortController | null>(null);
  const farmerAbortRef = useRef<AbortController | null>(null);

  const loadBaseData = useCallback(async () => {
    baseAbortRef.current?.abort();
    const controller = new AbortController();
    baseAbortRef.current = controller;
    const { signal } = controller;

    setFarmersLoading(true);
    setFarmersError(null);
    if (canViewFinancePayables) {
      setPayablesLoading(true);
      setPayablesError(null);
    } else {
      setTotalPayables(null);
      setPayablesLoading(false);
      setPayablesError(null);
    }

    const tasks: Promise<unknown>[] = [
      getAllFarmers(signal)
        .then((list) => {
          if (!signal.aborted) {
            setFarmers(list);
            setFarmersLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setFarmers([]);
          setFarmersError(normalizeApiError(err).message);
          setFarmersLoading(false);
        }),
    ];

    if (canViewFinancePayables) {
      tasks.push(
        getAccountsPayableReportNullSafe(signal)
          .then((val) => {
            if (!signal.aborted) {
              setTotalPayables(val);
              setPayablesLoading(false);
            }
          })
          .catch((err) => {
            if (axios.isCancel(err) || signal.aborted) return;
            setTotalPayables(null);
            setPayablesError(normalizeApiError(err).message);
            setPayablesLoading(false);
          }),
      );
    }

    await Promise.allSettled(tasks);
  }, [canViewFinancePayables]);

  const loadSelectedFarmer = useCallback(async (farmerId: string) => {
    farmerAbortRef.current?.abort();
    if (!farmerId) {
      setFarmerSummary(null);
      setHistory([]);
      setSummaryError(null);
      setHistoryError(null);
      setSummaryLoading(false);
      setHistoryLoading(false);
      return;
    }

    const controller = new AbortController();
    farmerAbortRef.current = controller;
    const { signal } = controller;

    setSummaryLoading(true);
    setSummaryError(null);
    setHistoryLoading(true);
    setHistoryError(null);

    await Promise.allSettled([
      getFarmerProcurementSummaryReport(farmerId, signal)
        .then((d) => {
          if (!signal.aborted) {
            setFarmerSummary(d);
            setSummaryLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setFarmerSummary(null);
          setSummaryError(normalizeApiError(err).message);
          setSummaryLoading(false);
        }),

      getProcurementsByFarmer(farmerId, signal)
        .then((list) => {
          if (!signal.aborted) {
            setHistory(list);
            setHistoryLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setHistory([]);
          setHistoryError(normalizeApiError(err).message);
          setHistoryLoading(false);
        }),
    ]);
  }, []);

  useEffect(() => {
    void loadBaseData();
    return () => {
      baseAbortRef.current?.abort();
      farmerAbortRef.current?.abort();
    };
  }, [loadBaseData, refreshTick]);

  useEffect(() => {
    void loadSelectedFarmer(selectedFarmerId);
  }, [selectedFarmerId, loadSelectedFarmer, refreshTick]);

  useEffect(() => {
    onLoadingChange?.(farmersLoading || payablesLoading || summaryLoading || historyLoading);
  }, [farmersLoading, payablesLoading, summaryLoading, historyLoading, onLoadingChange]);

  const filteredHistory = history.filter((p) => {
    if (!dateRange.startDate && !dateRange.endDate) return true;
    if (dateRange.startDate && p.procurementDate < dateRange.startDate) return false;
    if (dateRange.endDate && p.procurementDate > dateRange.endDate) return false;
    return true;
  });

  const historyColumns: ReportColumn<Procurement>[] = [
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
      key: 'rate',
      header: 'Rate / kg',
      align: 'right',
      sortValue: (r) => r.pricePerKg,
      render: (r) => <span className="tabular-nums">{formatCurrency(r.pricePerKg)}</span>,
    },
    {
      key: 'total',
      header: 'Total',
      align: 'right',
      sortValue: (r) => r.totalAmount,
      render: (r) => <span className="tabular-nums font-medium">{formatCurrency(r.totalAmount)}</span>,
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
      header: 'Balance',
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

  return (
    <div className="space-y-6">
      {/* Mill-wide Snapshot Cards */}
      <div className={`grid grid-cols-1 gap-4 ${canViewFinancePayables ? 'sm:grid-cols-2' : ''}`}>
        <ReportSummaryCard
          label="Registered Farmers"
          value={farmersError ? '—' : formatCount(farmers.length)}
          subtext={farmersError ?? 'Source: GET /api/v1/farmers'}
          icon={Tractor}
          accent="brand"
          loading={farmersLoading}
        />
        {canViewFinancePayables && (
          payablesError ? (
            <Card>
              <ErrorState
                title="Could not load total payables"
                message={payablesError}
                onRetry={loadBaseData}
              />
            </Card>
          ) : (
            <ReportSummaryCard
              label="Total Outstanding Payables (All Farmers)"
              value={formatCurrency(totalPayables)}
              subtext="Source: GET /api/v1/reports/accounting/payables (Provisional)"
              icon={Clock}
              accent="warning"
              loading={payablesLoading}
              provisional
            />
          )
        )}
      </div>

      {/* Missing API Placeholder: All-Farmers Balance & Payment Summary */}
      <ReportPlaceholderCard
        title="All-Farmers Payment & Outstanding Balances Report"
        description="Mill-wide ranked summary table showing total lots, weight, invoiced value, paid amount, and outstanding balance for every farmer."
        missingEndpoint="GET /api/v1/reports/farmer-procurement/summaries"
        reason="FarmerProcurementReportServiceImpl defines getAllFarmerProcurementSummaries(), but FarmerProcurementReportController does not expose an HTTP endpoint for it yet."
        relatedNote="Use the farmer selector below to view any individual farmer's real backend summary and procurement history."
      />

      {/* Per-Farmer Selector */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Individual Farmer Report Lookup"
          subtitle="GET /api/v1/reports/farmer-procurement/summary/{farmerId} & GET /api/v1/procurements/farmer/{farmerId}"
        />
        <CardBody className="space-y-5">
          {farmersError ? (
            <ErrorState message={farmersError} onRetry={loadBaseData} />
          ) : (
            <div className="max-w-md print:hidden">
              <label
                htmlFor="report-farmer-select"
                className="mb-1.5 block text-xs font-semibold text-ink-secondary"
              >
                Select Farmer
              </label>
              <select
                id="report-farmer-select"
                value={selectedFarmerId}
                onChange={(e) => setSelectedFarmerId(e.target.value)}
                disabled={farmersLoading}
                className="h-10 w-full rounded-xl border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:ring-2 focus:ring-brand-ring/20 focus:outline-none"
              >
                <option value="">— Choose a farmer to load report —</option>
                {farmers.map((f) => (
                  <option key={f.id} value={String(f.id)}>
                    {f.fullName} ({f.farmerCode}){f.active ? '' : ' · Inactive'}
                  </option>
                ))}
              </select>
            </div>
          )}

          {!selectedFarmerId ? (
            <EmptyState
              icon={Tractor}
              title="No farmer selected"
              description="Select a farmer above to inspect their backend-calculated procurement totals, payment status, and full lot history."
            />
          ) : summaryError ? (
            <ErrorState
              message={summaryError}
              onRetry={() => void loadSelectedFarmer(selectedFarmerId)}
            />
          ) : (
            <>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
                <ReportSummaryCard
                  label="Total Lots (All-Time)"
                  value={formatCount(farmerSummary?.procurementCount)}
                  subtext={farmerSummary?.farmerName ?? undefined}
                  icon={Wheat}
                  accent="grain"
                  loading={summaryLoading}
                />
                <ReportSummaryCard
                  label="Total Net Weight (All-Time)"
                  value={formatWeight(farmerSummary?.totalNetWeight)}
                  subtext="Backend summary (not date filtered)"
                  icon={Scale}
                  accent="brand"
                  loading={summaryLoading}
                />
                <ReportSummaryCard
                  label="Total Amount / Paid"
                  value={formatCurrency(farmerSummary?.totalAmount)}
                  subtext={`Paid: ${formatCurrency(farmerSummary?.totalPaidAmount)}`}
                  icon={IndianRupee}
                  accent="success"
                  loading={summaryLoading}
                />
                <ReportSummaryCard
                  label="Outstanding Balance"
                  value={formatCurrency(farmerSummary?.totalBalanceAmount)}
                  subtext={`Status: ${
                    farmerSummary?.paymentStatus === 'NO_TRANSACTIONS'
                      ? 'No procurements'
                      : farmerSummary?.paymentStatus ?? '—'
                  }`}
                  icon={Clock}
                  accent="warning"
                  loading={summaryLoading}
                />
              </div>

              {(dateRange.startDate || dateRange.endDate) && (
                <Alert variant="info" title="Summary scope note">
                  The farmer summary KPI cards above reflect all-time totals from{' '}
                  <code>/api/v1/reports/farmer-procurement/summary/{selectedFarmerId}</code> (backend
                  endpoint does not accept date params). The date range filter applies to the
                  procurement history table below.
                </Alert>
              )}
            </>
          )}
        </CardBody>

        {selectedFarmerId && (
          <div className="border-t border-line">
            <ReportDataTable
              rows={filteredHistory}
              columns={historyColumns}
              rowKey={(r) => r.id}
              loading={historyLoading}
              error={historyError}
              onRetry={() => void loadSelectedFarmer(selectedFarmerId)}
              emptyTitle="No procurement history"
              emptyDescription="No procurement lots matched the selected farmer and date range."
              searchPlaceholder="Search code, variety, or status…"
              searchPredicate={(r, q) =>
                r.procurementCode.toLowerCase().includes(q) ||
                (r.paddyVariety ?? '').toLowerCase().includes(q) ||
                r.paymentStatus.toLowerCase().includes(q)
              }
              defaultSortKey="date"
              defaultSortDir="desc"
            />
          </div>
        )}
      </Card>
    </div>
  );
}
