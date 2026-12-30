import { useCallback, useEffect, useRef, useState } from 'react';
import axios from 'axios';
import {
  Cog,
  Eye,
  Percent,
  Scale,
  Wheat,
  X,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  getBatchWiseProductionReport,
  getMillingBatchSummaryReport,
  getMillingProductionReport,
} from '../../../api/reportsApi';
import { OwnershipTypeBadge, MillingTypeBadge } from '../../milling/MillingBadges';
import { PaymentStatusBadge } from '../../procurements/PaymentStatusBadge';
import { Alert } from '../../ui/Alert';
import { Button } from '../../ui/Button';
import { Card, CardBody, CardHeader } from '../../ui/Card';
import { ErrorState } from '../../ui/States';
import { normalizeApiError } from '../../../lib/errors';
import {
  formatCount,
  formatCurrency,
  formatDateOnly,
  formatPercent,
  formatWeight,
} from '../../../lib/format';
import type {
  BatchWiseProductionDTO,
  MillingBatchSummaryDTO,
  MillingProductionSummaryDTO,
  ReportDateRange,
} from '../../../types/reports';
import { HorizontalBarChart, SegmentedDistributionBar } from '../ReportCharts';
import { ReportDataTable, type ReportColumn } from '../ReportDataTable';
import { ReportSummaryCard } from '../ReportSummaryCard';

interface MillingReportsSectionProps {
  dateRange: ReportDateRange;
  refreshTick: number;
  onLoadingChange?: (loading: boolean) => void;
}

export function MillingReportsSection({
  dateRange,
  refreshTick,
  onLoadingChange,
}: MillingReportsSectionProps) {
  const [production, setProduction] = useState<MillingProductionSummaryDTO | null>(null);
  const [prodLoading, setProdLoading] = useState(true);
  const [prodError, setProdError] = useState<string | null>(null);

  const [batches, setBatches] = useState<BatchWiseProductionDTO[]>([]);
  const [batchesLoading, setBatchesLoading] = useState(true);
  const [batchesError, setBatchesError] = useState<string | null>(null);

  const [selectedBatch, setSelectedBatch] = useState<MillingBatchSummaryDTO | null>(null);
  const [batchDetailLoading, setBatchDetailLoading] = useState(false);
  const [batchDetailError, setBatchDetailError] = useState<string | null>(null);

  const abortRef = useRef<AbortController | null>(null);
  const detailAbortRef = useRef<AbortController | null>(null);

  const loadData = useCallback(async () => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    const { signal } = controller;

    setProdLoading(true);
    setProdError(null);
    setBatchesLoading(true);
    setBatchesError(null);

    await Promise.allSettled([
      getMillingProductionReport(dateRange, signal)
        .then((d) => {
          if (!signal.aborted) {
            setProduction(d);
            setProdLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setProduction(null);
          setProdError(normalizeApiError(err).message);
          setProdLoading(false);
        }),

      getBatchWiseProductionReport(
        dateRange.startDate && dateRange.endDate
          ? { startDate: dateRange.startDate, endDate: dateRange.endDate }
          : undefined,
        signal,
      )
        .then((d) => {
          if (!signal.aborted) {
            setBatches(d);
            setBatchesLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setBatches([]);
          setBatchesError(normalizeApiError(err).message);
          setBatchesLoading(false);
        }),
    ]);
  }, [dateRange]);

  useEffect(() => {
    void loadData();
    return () => {
      abortRef.current?.abort();
      detailAbortRef.current?.abort();
    };
  }, [loadData, refreshTick]);

  useEffect(() => {
    onLoadingChange?.(prodLoading || batchesLoading);
  }, [prodLoading, batchesLoading, onLoadingChange]);

  async function handleInspectBatch(batchId: number) {
    detailAbortRef.current?.abort();
    const controller = new AbortController();
    detailAbortRef.current = controller;

    setSelectedBatch(null);
    setBatchDetailError(null);
    setBatchDetailLoading(true);

    try {
      const detail = await getMillingBatchSummaryReport(batchId, controller.signal);
      if (!controller.signal.aborted) {
        setSelectedBatch(detail);
        setBatchDetailLoading(false);
      }
    } catch (err) {
      if (axios.isCancel(err) || controller.signal.aborted) return;
      setBatchDetailError(normalizeApiError(err).message);
      setBatchDetailLoading(false);
    }
  }

  const columns: ReportColumn<BatchWiseProductionDTO>[] = [
    {
      key: 'code',
      header: 'Batch Code',
      sortValue: (r) => r.batchCode,
      render: (r) => (
        <Link
          to={`/milling/${r.id}`}
          className="font-mono text-[11px] font-semibold text-brand hover:underline"
        >
          {r.batchCode ?? `#${r.id}`}
        </Link>
      ),
    },
    {
      key: 'date',
      header: 'Date',
      sortValue: (r) => r.millingDate,
      render: (r) => <span className="whitespace-nowrap">{formatDateOnly(r.millingDate)}</span>,
    },
    {
      key: 'variety',
      header: 'Variety',
      sortValue: (r) => r.paddyVariety,
      render: (r) => r.paddyVariety ?? '—',
    },
    {
      key: 'ownership',
      header: 'Ownership',
      sortValue: (r) => r.ownershipType,
      render: (r) =>
        r.ownershipType === 'MILL_OWNED' || r.ownershipType === 'FARMER_OWNED' ? (
          <OwnershipTypeBadge ownership={r.ownershipType} />
        ) : (
          <span className="text-ink-muted">{r.ownershipType ?? '—'}</span>
        ),
    },
    {
      key: 'input',
      header: 'Input Paddy',
      align: 'right',
      sortValue: (r) => r.inputPaddyWeight,
      render: (r) => <span className="tabular-nums font-medium">{formatWeight(r.inputPaddyWeight)}</span>,
    },
    {
      key: 'head',
      header: 'Head Rice',
      align: 'right',
      sortValue: (r) => r.headRiceWeight,
      render: (r) => <span className="tabular-nums">{formatWeight(r.headRiceWeight)}</span>,
    },
    {
      key: 'broken',
      header: 'Broken',
      align: 'right',
      sortValue: (r) => r.brokenRiceWeight,
      render: (r) => <span className="tabular-nums">{formatWeight(r.brokenRiceWeight)}</span>,
    },
    {
      key: 'bran',
      header: 'Bran',
      align: 'right',
      sortValue: (r) => r.branWeight,
      render: (r) => <span className="tabular-nums">{formatWeight(r.branWeight)}</span>,
    },
    {
      key: 'husk',
      header: 'Husk',
      align: 'right',
      sortValue: (r) => r.huskWeight,
      render: (r) => <span className="tabular-nums">{formatWeight(r.huskWeight)}</span>,
    },
    {
      key: 'loss',
      header: 'Loss',
      align: 'right',
      sortValue: (r) => r.processingLossWeight,
      render: (r) => (
        <span className="tabular-nums text-danger">{formatWeight(r.processingLossWeight)}</span>
      ),
    },
    {
      key: 'action',
      header: 'Summary',
      align: 'center',
      render: (r) => (
        <Button
          variant="ghost"
          size="sm"
          onClick={() => void handleInspectBatch(r.id)}
          className="h-7 px-2 text-[11px] print:hidden"
        >
          <Eye className="h-3 w-3" />
          View
        </Button>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      {/* KPI Cards */}
      {prodError ? (
        <Card>
          <ErrorState title="Could not load milling production summary" message={prodError} onRetry={loadData} />
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <ReportSummaryCard
            label="Milling Batches"
            value={formatCount(production?.batchCount)}
            subtext="Source: /api/v1/reports/milling/production"
            icon={Cog}
            accent="brand"
            loading={prodLoading}
          />
          <ReportSummaryCard
            label="Input Paddy Processed"
            value={formatWeight(production?.totalInputPaddyWeight)}
            subtext={`Total output: ${formatWeight(production?.totalOutputWeight)}`}
            icon={Wheat}
            accent="grain"
            loading={prodLoading}
          />
          <ReportSummaryCard
            label="Head Rice Produced"
            value={formatWeight(production?.totalHeadRiceWeight)}
            subtext={`Broken rice: ${formatWeight(production?.totalBrokenRiceWeight)}`}
            icon={Scale}
            accent="success"
            loading={prodLoading}
          />
          <ReportSummaryCard
            label="Recovery Percentage*"
            value={formatPercent(production?.millingRecoveryPercentage)}
            subtext="Backend: total output ÷ input paddy"
            icon={Percent}
            accent="info"
            loading={prodLoading}
          />
        </div>
      )}

      {/* Backend Recovery Formula Caveat */}
      <Alert variant="info" title="*About the backend milling recovery percentage">
        The backend endpoint <code className="font-mono">/api/v1/reports/milling/production</code>{' '}
        calculates <strong>millingRecoveryPercentage</strong> as{' '}
        <code>totalOutputWeight ÷ totalInputPaddyWeight × 100</code>, which includes head rice,
        broken rice, rice bran, and rice husk combined (not head-rice-only yield). The frontend
        displays the backend value verbatim without recalculating it.
      </Alert>

      {/* Output & By-product Breakdown */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Production, By-Product & Wastage Composition"
          subtitle="Weight distribution returned directly by /api/v1/reports/milling/production"
        />
        <CardBody className="space-y-6">
          <SegmentedDistributionBar
            segments={[
              { label: 'Head Rice', value: production?.totalHeadRiceWeight ?? null, color: '#154c3b' },
              { label: 'Broken Rice', value: production?.totalBrokenRiceWeight ?? null, color: '#248063' },
              { label: 'Rice Bran', value: production?.totalBranWeight ?? null, color: '#b67a21' },
              { label: 'Rice Husk', value: production?.totalHuskWeight ?? null, color: '#cf9238' },
              { label: 'Processing Loss', value: production?.totalProcessingLossWeight ?? null, color: '#991b1b' },
            ]}
            valueFormatter={(v) => formatWeight(v)}
            emptyLabel="No milling output weights recorded for the selected period."
          />

          <div className="border-t border-line pt-5">
            <HorizontalBarChart
              data={[
                { label: 'Input Paddy', value: production?.totalInputPaddyWeight ?? null, color: '#10241d' },
                { label: 'Head Rice', value: production?.totalHeadRiceWeight ?? null, color: '#154c3b' },
                { label: 'Broken Rice', value: production?.totalBrokenRiceWeight ?? null, color: '#248063' },
                { label: 'Rice Bran (By-product)', value: production?.totalBranWeight ?? null, color: '#b67a21' },
                { label: 'Rice Husk (By-product)', value: production?.totalHuskWeight ?? null, color: '#cf9238' },
                { label: 'Processing Loss (Wastage)', value: production?.totalProcessingLossWeight ?? null, color: '#991b1b' },
              ]}
              valueFormatter={(v) => formatWeight(v)}
            />
          </div>
        </CardBody>
      </Card>

      {/* Selected Batch Summary Drawer/Card */}
      {(batchDetailLoading || batchDetailError || selectedBatch) && (
        <Card className="border-brand/30 bg-brand-soft/20 print:break-inside-avoid print:shadow-none">
          <CardHeader
            title={
              selectedBatch
                ? `Batch Summary: ${selectedBatch.batchCode ?? `#${selectedBatch.id}`}`
                : 'Milling Batch Summary'
            }
            subtitle="Source: GET /api/v1/reports/milling/summary/{batchId}"
            action={
              <Button
                variant="ghost"
                size="sm"
                onClick={() => {
                  setSelectedBatch(null);
                  setBatchDetailError(null);
                }}
                className="print:hidden"
              >
                <X className="h-3.5 w-3.5" />
                Close
              </Button>
            }
          />
          <CardBody>
            {batchDetailLoading ? (
              <p className="text-xs text-ink-muted">Loading batch summary…</p>
            ) : batchDetailError ? (
              <ErrorState message={batchDetailError} />
            ) : selectedBatch ? (
              <div className="grid grid-cols-2 gap-4 text-xs sm:grid-cols-3 lg:grid-cols-5">
                <div>
                  <p className="text-ink-muted">Milling Date</p>
                  <p className="mt-1 font-semibold text-ink">{formatDateOnly(selectedBatch.millingDate)}</p>
                </div>
                <div>
                  <p className="text-ink-muted">Farmer</p>
                  <p className="mt-1 font-semibold text-ink">{selectedBatch.farmerName ?? '—'}</p>
                </div>
                <div>
                  <p className="text-ink-muted">Type</p>
                  <div className="mt-1">
                    {selectedBatch.millingType ? (
                      <MillingTypeBadge type={selectedBatch.millingType} />
                    ) : (
                      '—'
                    )}
                  </div>
                </div>
                <div>
                  <p className="text-ink-muted">Total Charge</p>
                  <p className="tabular-nums mt-1 font-semibold text-ink">
                    {formatCurrency(selectedBatch.totalMillingCharge)}
                  </p>
                </div>
                <div>
                  <p className="text-ink-muted">Payment Status</p>
                  <div className="mt-1">
                    {selectedBatch.paymentStatus === 'PAID' ||
                    selectedBatch.paymentStatus === 'PARTIALLY_PAID' ||
                    selectedBatch.paymentStatus === 'UNPAID' ? (
                      <PaymentStatusBadge status={selectedBatch.paymentStatus} />
                    ) : (
                      selectedBatch.paymentStatus ?? '—'
                    )}
                  </div>
                </div>
                <div>
                  <p className="text-ink-muted">Input Paddy</p>
                  <p className="tabular-nums mt-1 font-semibold">{formatWeight(selectedBatch.inputPaddyWeight)}</p>
                </div>
                <div>
                  <p className="text-ink-muted">Head Rice</p>
                  <p className="tabular-nums mt-1 font-semibold">{formatWeight(selectedBatch.headRiceWeight)}</p>
                </div>
                <div>
                  <p className="text-ink-muted">Broken Rice</p>
                  <p className="tabular-nums mt-1 font-semibold">{formatWeight(selectedBatch.brokenRiceWeight)}</p>
                </div>
                <div>
                  <p className="text-ink-muted">Bran / Husk</p>
                  <p className="tabular-nums mt-1 font-semibold">
                    {formatWeight(selectedBatch.branWeight)} / {formatWeight(selectedBatch.huskWeight)}
                  </p>
                </div>
                <div>
                  <p className="text-ink-muted">Processing Loss</p>
                  <p className="tabular-nums mt-1 font-semibold text-danger">
                    {formatWeight(selectedBatch.processingLossWeight)}
                  </p>
                </div>
              </div>
            ) : null}
          </CardBody>
        </Card>
      )}

      {/* Batch-wise Production Table */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Batch-wise Production Report"
          subtitle="Source: GET /api/v1/reports/milling/batch-wise"
        />
        <ReportDataTable
          rows={batches}
          columns={columns}
          rowKey={(r) => r.id}
          loading={batchesLoading}
          error={batchesError}
          onRetry={loadData}
          emptyTitle="No milling batches found"
          emptyDescription="No active milling batches were found for the selected date range."
          searchPlaceholder="Search batch code, variety, or farmer…"
          searchPredicate={(r, q) =>
            (r.batchCode ?? '').toLowerCase().includes(q) ||
            (r.paddyVariety ?? '').toLowerCase().includes(q) ||
            (r.farmerName ?? '').toLowerCase().includes(q)
          }
          defaultSortKey="date"
          defaultSortDir="desc"
        />
      </Card>
    </div>
  );
}
