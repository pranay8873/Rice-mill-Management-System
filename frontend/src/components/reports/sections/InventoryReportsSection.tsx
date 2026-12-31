import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  AlertTriangle,
  ArrowLeftRight,
  Boxes,
  IndianRupee,
  Package,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  getAllInventoryItems,
  getLowStockItems,
  getTransactionsAcrossItems,
} from '../../../api/inventoryApi';
import { getInventorySummaryReportNullSafe } from '../../../api/reportsApi';
import {
  StockStatusBadge,
  TransactionTypeBadge,
} from '../../inventory/InventoryBadges';
import { Alert } from '../../ui/Alert';
import { Badge } from '../../ui/Badge';
import { Card, CardBody, CardHeader } from '../../ui/Card';
import { ErrorState } from '../../ui/States';
import { normalizeApiError } from '../../../lib/errors';
import {
  formatCount,
  formatCurrency,
  formatDateTime,
} from '../../../lib/format';
import {
  INVENTORY_CATEGORY_LABELS,
  REFERENCE_TYPE_LABELS,
  formatStockQuantity,
  type InventoryItem,
  type InventoryTransaction,
} from '../../../types/inventory';
import type { InventorySummaryReportDTO, ReportDateRange } from '../../../types/reports';
import { HorizontalBarChart } from '../ReportCharts';
import { ProvisionalBanner } from '../ProvisionalBanner';
import { ReportDataTable, type ReportColumn } from '../ReportDataTable';
import { ReportPlaceholderCard } from '../ReportPlaceholderCard';
import { ReportSummaryCard } from '../ReportSummaryCard';

interface InventoryReportsSectionProps {
  dateRange: ReportDateRange;
  refreshTick: number;
  onLoadingChange?: (loading: boolean) => void;
}

export function InventoryReportsSection({
  dateRange,
  refreshTick,
  onLoadingChange,
}: InventoryReportsSectionProps) {
  const [summary, setSummary] = useState<InventorySummaryReportDTO | null>(null);
  const [summaryLoading, setSummaryLoading] = useState(true);
  const [summaryError, setSummaryError] = useState<string | null>(null);

  const [items, setItems] = useState<InventoryItem[]>([]);
  const [itemsLoading, setItemsLoading] = useState(true);
  const [itemsError, setItemsError] = useState<string | null>(null);

  const [lowStock, setLowStock] = useState<InventoryItem[]>([]);
  const [lowStockLoading, setLowStockLoading] = useState(true);
  const [lowStockError, setLowStockError] = useState<string | null>(null);

  const [transactions, setTransactions] = useState<InventoryTransaction[]>([]);
  const [txLoading, setTxLoading] = useState(false);
  const [txError, setTxError] = useState<string | null>(null);
  const [txFailedItems, setTxFailedItems] = useState(0);

  const abortRef = useRef<AbortController | null>(null);

  const loadData = useCallback(async () => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    const { signal } = controller;

    setSummaryLoading(true);
    setSummaryError(null);
    setItemsLoading(true);
    setItemsError(null);
    setLowStockLoading(true);
    setLowStockError(null);
    setTxError(null);
    setTxFailedItems(0);

    await Promise.allSettled([
      getInventorySummaryReportNullSafe(signal)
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

      getLowStockItems(signal)
        .then((d) => {
          if (!signal.aborted) {
            setLowStock(d);
            setLowStockLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setLowStock([]);
          setLowStockError(normalizeApiError(err).message);
          setLowStockLoading(false);
        }),

      getAllInventoryItems(signal)
        .then(async (list) => {
          if (signal.aborted) return;
          setItems(list);
          setItemsLoading(false);

          setTxLoading(true);
          try {
            const { transactions: txs, failedItemCount } = await getTransactionsAcrossItems(list, signal);
            if (!signal.aborted) {
              setTransactions(txs);
              setTxFailedItems(failedItemCount);
              setTxLoading(false);
            }
          } catch (err) {
            if (axios.isCancel(err) || signal.aborted) return;
            setTransactions([]);
            setTxError(normalizeApiError(err).message);
            setTxLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setItems([]);
          setItemsError(normalizeApiError(err).message);
          setItemsLoading(false);
          setTransactions([]);
          setTxLoading(false);
        }),
    ]);
  }, []);

  useEffect(() => {
    void loadData();
    return () => abortRef.current?.abort();
  }, [loadData, refreshTick]);

  useEffect(() => {
    onLoadingChange?.(summaryLoading || itemsLoading || lowStockLoading || txLoading);
  }, [summaryLoading, itemsLoading, lowStockLoading, txLoading, onLoadingChange]);

  const filteredTransactions = useMemo(() => {
    if (!dateRange.startDate && !dateRange.endDate) return transactions;
    return transactions.filter((tx) => {
      const dateOnly = tx.transactionDate?.slice(0, 10) ?? '';
      if (!dateOnly) return false;
      if (dateRange.startDate && dateOnly < dateRange.startDate) return false;
      if (dateRange.endDate && dateOnly > dateRange.endDate) return false;
      return true;
    });
  }, [transactions, dateRange]);

  const itemById = useMemo(() => {
    const map = new Map<number, InventoryItem>();
    for (const item of items) {
      map.set(item.id, item);
    }
    return map;
  }, [items]);

  const itemCountByCategory = useMemo(() => {
    const counts = new Map<string, number>();
    for (const item of items) {
      const label = INVENTORY_CATEGORY_LABELS[item.category] ?? item.category;
      counts.set(label, (counts.get(label) ?? 0) + 1);
    }
    return Array.from(counts.entries())
      .map(([label, value]) => ({ label, value, color: '#154c3b' }))
      .sort((a, b) => b.value - a.value);
  }, [items]);

  const itemColumns: ReportColumn<InventoryItem>[] = [
    {
      key: 'code',
      header: 'Item Code',
      sortValue: (r) => r.itemCode,
      render: (r) => (
        <Link
          to={`/inventory/${r.id}`}
          className="font-mono text-[11px] font-semibold text-brand hover:underline"
        >
          {r.itemCode}
        </Link>
      ),
    },
    {
      key: 'name',
      header: 'Item Name',
      sortValue: (r) => r.itemName,
      render: (r) => <span className="font-medium text-ink">{r.itemName}</span>,
    },
    {
      key: 'category',
      header: 'Category',
      sortValue: (r) => r.category,
      render: (r) => <Badge variant="neutral">{INVENTORY_CATEGORY_LABELS[r.category] ?? r.category}</Badge>,
    },
    {
      key: 'ownership',
      header: 'Ownership',
      sortValue: (r) => r.ownershipType ?? '',
      render: (r) => (
        <span className="text-[11px] text-ink-secondary">
          {r.ownershipType === 'MILL_OWNED'
            ? 'Mill Owned'
            : r.ownershipType === 'FARMER_OWNED'
              ? 'Farmer Owned'
              : r.ownershipType ?? '—'}
        </span>
      ),
    },
    {
      key: 'stock',
      header: 'Current Stock',
      align: 'right',
      sortValue: (r) => r.currentStock,
      render: (r) => (
        <span className="tabular-nums font-semibold">
          {formatStockQuantity(r.currentStock, r.unitOfMeasurement)}
        </span>
      ),
    },
    {
      key: 'reorder',
      header: 'Min / Max',
      align: 'right',
      sortValue: (r) => r.minimumStockLevel,
      render: (r) => (
        <span className="tabular-nums text-[11px] text-ink-muted">
          {formatStockQuantity(r.minimumStockLevel, r.unitOfMeasurement)} /{' '}
          {formatStockQuantity(r.maximumStockLevel, r.unitOfMeasurement)}
        </span>
      ),
    },
    {
      key: 'unitCost',
      header: 'Unit Cost',
      align: 'right',
      sortValue: (r) => r.unitCost,
      render: (r) => <span className="tabular-nums">{formatCurrency(r.unitCost)}</span>,
    },
    {
      key: 'stockValue',
      header: 'Stock Value*',
      align: 'right',
      sortValue: (r) => r.stockValue,
      render: (r) => (
        <span className="tabular-nums font-semibold">{formatCurrency(r.stockValue)}</span>
      ),
    },
    {
      key: 'health',
      header: 'Status',
      align: 'center',
      sortValue: (r) => (r.currentStock <= 0 ? 0 : r.lowStock ? 1 : 2),
      render: (r) => <StockStatusBadge item={r} />,
    },
  ];

  const txColumns: ReportColumn<InventoryTransaction>[] = [
    {
      key: 'date',
      header: 'Date / Time',
      sortValue: (r) => r.transactionDate,
      render: (r) => <span className="whitespace-nowrap">{formatDateTime(r.transactionDate)}</span>,
    },
    {
      key: 'item',
      header: 'Item',
      sortValue: (r) => r.itemName,
      render: (r) => (
        <Link to={`/inventory/${r.inventoryItemId}`} className="font-medium text-brand hover:underline">
          {r.itemName} <span className="font-mono text-[10px] text-ink-muted">({r.itemCode})</span>
        </Link>
      ),
    },
    {
      key: 'type',
      header: 'Type',
      align: 'center',
      sortValue: (r) => r.transactionType,
      render: (r) => <TransactionTypeBadge type={r.transactionType} />,
    },
    {
      key: 'qty',
      header: 'Quantity',
      align: 'right',
      sortValue: (r) => r.quantity,
      render: (r) => {
        const unit = itemById.get(r.inventoryItemId)?.unitOfMeasurement;
        return (
          <span className="tabular-nums font-semibold">
            {formatStockQuantity(r.quantity, unit)}
          </span>
        );
      },
    },
    {
      key: 'unitCost',
      header: 'Unit Cost',
      align: 'right',
      sortValue: (r) => r.unitCost,
      render: (r) => <span className="tabular-nums">{formatCurrency(r.unitCost)}</span>,
    },
    {
      key: 'totalCost',
      header: 'Total Cost',
      align: 'right',
      sortValue: (r) => r.totalCost,
      render: (r) => <span className="tabular-nums">{formatCurrency(r.totalCost)}</span>,
    },
    {
      key: 'ref',
      header: 'Reference',
      sortValue: (r) => r.referenceType,
      render: (r) => (
        <span className="text-[11px] text-ink-secondary">
          {REFERENCE_TYPE_LABELS[r.referenceType] ?? r.referenceType}
          {r.referenceId !== null ? ` #${r.referenceId}` : ''}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <ProvisionalBanner
        compact
        title="Current Stock Valuation Note (Snapshot Only)"
        description="Inventory summary and stock valuation reflect current on-hand stock multiplied by current item unit cost (backend InventoryReportServiceImpl). Historical as-of-date valuation and FIFO/weighted-average costing are not yet implemented; date filters apply only to the Inventory Movement table below."
      />

      {/* KPI Cards */}
      {summaryError ? (
        <Card>
          <ErrorState title="Could not load inventory summary" message={summaryError} onRetry={loadData} />
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <ReportSummaryCard
            label="Active Inventory Items"
            value={formatCount(summary?.totalItems)}
            subtext="Source: /api/v1/reports/inventory/summary"
            icon={Boxes}
            accent="brand"
            loading={summaryLoading}
          />
          <ReportSummaryCard
            label="Low Stock Alerts"
            value={formatCount(summary?.lowStockItemsCount)}
            subtext="Items at or below minimum threshold"
            icon={AlertTriangle}
            accent={
              summary?.lowStockItemsCount === null || summary?.lowStockItemsCount === undefined
                ? 'brand'
                : summary.lowStockItemsCount > 0
                  ? 'danger'
                  : 'success'
            }
            loading={summaryLoading}
          />
          <ReportSummaryCard
            label="Current Stock Valuation"
            value={formatCurrency(summary?.totalStockValue)}
            subtext="Current stock × item unit cost (snapshot)"
            icon={IndianRupee}
            accent="grain"
            loading={summaryLoading}
            provisional
          />
          <ReportSummaryCard
            label="Stock Movements Shown"
            value={txLoading ? '…' : formatCount(filteredTransactions.length)}
            subtext="Aggregated from per-item transaction logs"
            icon={ArrowLeftRight}
            accent="info"
            loading={txLoading}
          />
        </div>
      )}

      {/* Category Distribution & Low Stock Snapshot */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <Card className="print:break-inside-avoid print:shadow-none">
          <CardHeader
            title="Active Items by Category"
            subtitle="Counts from /api/v1/inventory/items (mixed units — not summed across categories)"
          />
          <CardBody>
            <HorizontalBarChart
              data={itemCountByCategory}
              valueFormatter={(v) => `${formatCount(v)} item${v === 1 ? '' : 's'}`}
              emptyTitle="No inventory items"
              emptyDescription="No active inventory items were returned."
            />
          </CardBody>
        </Card>

        <Card className="print:break-inside-avoid print:shadow-none">
          <CardHeader
            title="Low Stock Items"
            subtitle="Source: /api/v1/inventory/items/low-stock (used instead of /reports/inventory/low-stock which hardcodes item stockValue to 0)"
          />
          <CardBody>
            {lowStockError ? (
              <ErrorState message={lowStockError} onRetry={loadData} />
            ) : lowStockLoading ? (
              <p className="text-xs text-ink-muted">Loading low stock items…</p>
            ) : lowStock.length === 0 ? (
              <div className="flex items-center gap-2 rounded-xl border border-emerald-200 bg-success-soft px-4 py-3 text-xs font-medium text-success">
                <Package className="h-4 w-4 shrink-0" />
                No active items are currently at or below their minimum stock threshold.
              </div>
            ) : (
              <div>
                <ul className="divide-y divide-line">
                  {lowStock.slice(0, 8).map((item) => (
                    <li key={item.id} className="flex items-center justify-between gap-3 py-2.5 text-xs">
                      <div className="min-w-0">
                        <Link
                          to={`/inventory/${item.id}`}
                          className="truncate font-semibold text-brand hover:underline"
                        >
                          {item.itemName}
                        </Link>
                        <p className="font-mono text-[10px] text-ink-muted">{item.itemCode}</p>
                      </div>
                      <div className="shrink-0 text-right">
                        <p className="tabular-nums font-semibold text-danger">
                          {formatStockQuantity(item.currentStock, item.unitOfMeasurement)}
                        </p>
                        <p className="tabular-nums text-[10px] text-ink-muted">
                          Min: {formatStockQuantity(item.minimumStockLevel, item.unitOfMeasurement)}
                        </p>
                      </div>
                    </li>
                  ))}
                </ul>
                {lowStock.length > 8 && (
                  <p className="mt-3 border-t border-line pt-2.5 text-center text-[11px] text-ink-muted">
                    Showing 8 of {formatCount(lowStock.length)} low-stock items ·{' '}
                    <Link to="/inventory" className="font-semibold text-brand hover:underline">
                      View all in Inventory
                    </Link>
                  </p>
                )}
              </div>
            )}
          </CardBody>
        </Card>
      </div>

      {/* Current Stock Table */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Current Stock & Valuation Detail"
          subtitle="*stockValue is derived by the backend mapper (currentStock × unitCost) per active item."
        />
        <ReportDataTable
          rows={items}
          columns={itemColumns}
          rowKey={(r) => r.id}
          loading={itemsLoading}
          error={itemsError}
          onRetry={loadData}
          emptyTitle="No active inventory items"
          emptyDescription="Add inventory items in the Inventory module to populate this report."
          searchPlaceholder="Search code, name, or category…"
          searchPredicate={(r, q) =>
            r.itemCode.toLowerCase().includes(q) ||
            r.itemName.toLowerCase().includes(q) ||
            r.category.toLowerCase().includes(q)
          }
          defaultSortKey="stockValue"
          defaultSortDir="desc"
        />
      </Card>

      {/* Missing API Placeholder: Variety-wise Stock */}
      <ReportPlaceholderCard
        title="Variety-wise Stock Report"
        description="On-hand paddy and rice stock grouped by paddy variety (e.g. Sona Masoori, BPT-5204, RNR-15048)."
        missingEndpoint="GET /api/v1/reports/inventory/by-variety"
        reason="InventoryItem entities currently track category and itemName, without a dedicated paddyVariety attribute or variety-grouping report endpoint."
        relatedNote="Current item- and category-level stock is shown in the table above."
      />

      {/* Inventory Movement Table (per-item fallback with explicit caveat) */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Inventory Movement History"
          subtitle="Retrieved via per-item GET /api/v1/inventory/items/{id}/transactions because backend InventoryReportServiceImpl.getInventoryMovementsByDateRange() is currently a placeholder stub returning an empty list."
        />
        {txFailedItems > 0 && (
          <div className="border-b border-line px-5 py-3">
            <Alert variant="warning" title="Partial transaction fetch">
              Transactions could not be loaded for {txFailedItems} inventory item
              {txFailedItems === 1 ? '' : 's'}. Displayed movements may be incomplete.
            </Alert>
          </div>
        )}
        <ReportDataTable
          rows={filteredTransactions}
          columns={txColumns}
          rowKey={(r) => r.id}
          loading={txLoading}
          error={txError}
          onRetry={loadData}
          emptyTitle="No inventory movements found"
          emptyDescription="No stock-in, stock-out, or adjustment transactions matched the selected date range."
          searchPlaceholder="Search item, code, or reference…"
          searchPredicate={(r, q) =>
            r.itemName.toLowerCase().includes(q) ||
            r.itemCode.toLowerCase().includes(q) ||
            r.referenceType.toLowerCase().includes(q)
          }
          defaultSortKey="date"
          defaultSortDir="desc"
        />
      </Card>
    </div>
  );
}
