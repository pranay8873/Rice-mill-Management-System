import { useCallback, useEffect, useMemo, useState } from 'react';
import axios from 'axios';
import {
  ArrowDownLeft,
  ArrowLeft,
  ArrowUpRight,
  Cog,
  Pencil,
  RefreshCw,
  SlidersHorizontal,
  Trash2,
} from 'lucide-react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  getInventoryItemById,
  getInventoryItemTransactions,
} from '../api/inventoryApi';
import { DeactivateInventoryDialog } from '../components/inventory/DeactivateInventoryDialog';
import {
  CategoryBadge,
  StockStatusBadge,
} from '../components/inventory/InventoryBadges';
import { InventoryItemFormModal } from '../components/inventory/InventoryItemFormModal';
import { InventoryTransactionsTable } from '../components/inventory/InventoryTransactionsTable';
import { StockLevelBar } from '../components/inventory/StockLevelBar';
import { StockOperationModal } from '../components/inventory/StockOperationModal';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatCurrency, formatDateTime } from '../lib/format';
import {
  MILLING_LINKED_CATEGORIES,
  REFERENCE_TYPES,
  REFERENCE_TYPE_LABELS,
  TRANSACTION_TYPES,
  TRANSACTION_TYPE_LABELS,
  UNIT_LABELS,
  UNIT_SHORT_LABELS,
  formatStockQuantity,
  type InventoryItem,
  type InventoryTransaction,
  type ReferenceType,
  type StockOperationMode,
  type StockUpdateResult,
  type TransactionType,
} from '../types/inventory';

type TxTypeFilter = 'ALL' | TransactionType;
type TxRefFilter = 'ALL' | ReferenceType;

const selectClasses =
  'h-9 rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

function DetailField({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">{label}</dt>
      <dd className="mt-1 text-sm font-medium text-ink">{value}</dd>
    </div>
  );
}

export default function InventoryDetailPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER']);

  const [item, setItem] = useState<InventoryItem | null>(null);
  const [transactions, setTransactions] = useState<InventoryTransaction[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [isNotFound, setIsNotFound] = useState(false);

  // Transaction filters
  const [txTypeFilter, setTxTypeFilter] = useState<TxTypeFilter>('ALL');
  const [txRefFilter, setTxRefFilter] = useState<TxRefFilter>('ALL');
  const [txStartDate, setTxStartDate] = useState('');
  const [txEndDate, setTxEndDate] = useState('');

  // Modals
  const [editOpen, setEditOpen] = useState(false);
  const [stockModal, setStockModal] = useState<{ open: boolean; mode: StockOperationMode }>({
    open: false,
    mode: 'STOCK_IN',
  });
  const [deactivateOpen, setDeactivateOpen] = useState(false);

  const loadDetails = useCallback(
    async (signal?: AbortSignal) => {
      if (!id || !/^\d+$/.test(id)) {
        setIsNotFound(true);
        setError('The requested inventory item ID is invalid.');
        setLoading(false);
        return;
      }

      setLoading(true);
      setError(null);
      setIsNotFound(false);

      try {
        const [itemData, txData] = await Promise.all([
          getInventoryItemById(id, signal),
          getInventoryItemTransactions(id, signal),
        ]);
        if (signal?.aborted) return;
        setItem(itemData);
        setTransactions(txData);
      } catch (err) {
        if (axios.isCancel(err) || signal?.aborted) return;
        const normalized = normalizeApiError(err);
        setIsNotFound(normalized.status === 404);
        setError(normalized.message);
      } finally {
        if (!signal?.aborted) setLoading(false);
      }
    },
    [id],
  );

  useEffect(() => {
    const controller = new AbortController();
    void loadDetails(controller.signal);
    return () => controller.abort();
  }, [loadDetails]);

  const movementStats = useMemo(() => {
    let totalIn = 0;
    let totalOut = 0;
    let adjustments = 0;
    let millingPosts = 0;

    for (const tx of transactions) {
      if (tx.transactionType === 'STOCK_IN') totalIn += Number(tx.quantity ?? 0);
      else if (tx.transactionType === 'STOCK_OUT') totalOut += Number(tx.quantity ?? 0);
      else if (tx.transactionType === 'ADJUSTMENT') adjustments += 1;
      if (tx.referenceType === 'MILLING') millingPosts += 1;
    }

    return { totalIn, totalOut, adjustments, millingPosts };
  }, [transactions]);

  const txDateRangeInvalid = Boolean(txStartDate && txEndDate && txStartDate > txEndDate);

  const filteredTransactions = useMemo(() => {
    if (txDateRangeInvalid) return [];
    return transactions.filter((tx) => {
      if (txTypeFilter !== 'ALL' && tx.transactionType !== txTypeFilter) return false;
      if (txRefFilter !== 'ALL' && tx.referenceType !== txRefFilter) return false;
      if (txStartDate && tx.transactionDate.slice(0, 10) < txStartDate) return false;
      if (txEndDate && tx.transactionDate.slice(0, 10) > txEndDate) return false;
      return true;
    });
  }, [transactions, txTypeFilter, txRefFilter, txStartDate, txEndDate, txDateRangeInvalid]);

  function handleStockUpdated(result: StockUpdateResult, mode: StockOperationMode) {
    setStockModal({ open: false, mode: 'STOCK_IN' });
    const label =
      mode === 'STOCK_IN' ? 'Stock added' : mode === 'STOCK_OUT' ? 'Stock reduced' : 'Stock adjusted';
    showToast({
      title: label,
      description: `${result.item.itemCode}: ${formatStockQuantity(result.previousStock, result.item.unitOfMeasurement)} → ${formatStockQuantity(result.item.currentStock, result.item.unitOfMeasurement)}`,
      variant: 'success',
    });
    void loadDetails();
  }

  if (loading) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-10 w-64" />
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {Array.from({ length: 4 }).map((_, i) => (
            <Skeleton key={i} className="h-24 w-full" />
          ))}
        </div>
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  if (error || !item) {
    return (
      <div className="space-y-4">
        <Link to="/inventory">
          <Button variant="outline" size="sm">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Inventory
          </Button>
        </Link>
        <Card className="p-6">
          <ErrorState
            title={isNotFound ? 'Inventory item not found' : 'Unable to load inventory item'}
            message={error ?? 'The item record could not be loaded or may have been deactivated.'}
            onRetry={isNotFound ? undefined : () => void loadDetails()}
          />
        </Card>
      </div>
    );
  }

  const isMillingLinked = MILLING_LINKED_CATEGORIES.has(item.category);

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <Link
            to="/inventory"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-ink-muted hover:text-brand"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Inventory
          </Link>
          <div className="mt-2 flex flex-wrap items-center gap-2.5">
            <h1 className="text-2xl font-bold tracking-tight text-ink">{item.itemName}</h1>
            <span className="rounded-lg border border-line bg-surface-subtle px-2 py-0.5 font-mono text-xs font-semibold text-ink-secondary">
              {item.itemCode}
            </span>
            <CategoryBadge category={item.category} />
            <StockStatusBadge item={item} />
          </div>
          <p className="mt-1 text-sm text-ink-secondary">
            Unit: {UNIT_LABELS[item.unitOfMeasurement]} · Last updated {formatDateTime(item.updatedAt)}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => void loadDetails()}>
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && (
            <>
              <Button
                variant="primary"
                size="sm"
                onClick={() => setStockModal({ open: true, mode: 'STOCK_IN' })}
              >
                <ArrowDownLeft className="h-3.5 w-3.5" />
                Stock In
              </Button>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setStockModal({ open: true, mode: 'STOCK_OUT' })}
              >
                <ArrowUpRight className="h-3.5 w-3.5" />
                Stock Out
              </Button>
              <Button
                variant="secondary"
                size="sm"
                onClick={() => setStockModal({ open: true, mode: 'ADJUSTMENT' })}
              >
                <SlidersHorizontal className="h-3.5 w-3.5" />
                Adjust
              </Button>
              <Button variant="outline" size="sm" onClick={() => setEditOpen(true)}>
                <Pencil className="h-3.5 w-3.5" />
                Edit
              </Button>
              <Button variant="danger" size="sm" onClick={() => setDeactivateOpen(true)}>
                <Trash2 className="h-3.5 w-3.5" />
                Deactivate
              </Button>
            </>
          )}
        </div>
      </div>

      {/* KPI Cards */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Current Stock
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatStockQuantity(item.currentStock, item.unitOfMeasurement)}
          </p>
          <div className="mt-2.5">
            <StockLevelBar item={item} />
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Stock Valuation
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-success">
            {formatCurrency(item.stockValue)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">
            Current stock × unit cost
          </p>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Unit Cost
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatCurrency(item.unitCost)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">
            per {UNIT_SHORT_LABELS[item.unitOfMeasurement]}
          </p>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Ledger Summary
          </p>
          <div className="mt-1.5 space-y-1 text-xs">
            <div className="flex justify-between">
              <span className="text-ink-muted">Total In:</span>
              <span className="tabular-nums font-semibold text-success">
                +{formatStockQuantity(movementStats.totalIn, item.unitOfMeasurement)}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-ink-muted">Total Out:</span>
              <span className="tabular-nums font-semibold text-danger">
                -{formatStockQuantity(movementStats.totalOut, item.unitOfMeasurement)}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-ink-muted">Adjustments / Milling:</span>
              <span className="tabular-nums font-semibold text-ink">
                {movementStats.adjustments} / {movementStats.millingPosts}
              </span>
            </div>
          </div>
        </Card>
      </div>

      {/* Item Info + Linked Milling Info */}
      <div className="grid gap-6 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader title="Item Information" subtitle="Master data returned by backend API." />
          <CardBody>
            <dl className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
              <DetailField label="Item Code" value={item.itemCode} />
              <DetailField label="Item Name" value={item.itemName} />
              <DetailField label="Unit of Measurement" value={UNIT_LABELS[item.unitOfMeasurement]} />
              <DetailField
                label="Minimum Stock Level"
                value={formatStockQuantity(item.minimumStockLevel, item.unitOfMeasurement)}
              />
              <DetailField
                label="Maximum Stock Level"
                value={formatStockQuantity(item.maximumStockLevel, item.unitOfMeasurement)}
              />
              <DetailField
                label="Ownership Type"
                value="Not exposed by GET API (stored server-side)"
              />
              <DetailField label="Created At" value={formatDateTime(item.createdAt)} />
              <DetailField label="Updated At" value={formatDateTime(item.updatedAt)} />
              <DetailField label="Status" value={item.active ? 'Active' : 'Inactive'} />
            </dl>
          </CardBody>
        </Card>

        <Card>
          <CardHeader
            title="Integration Status"
            subtitle="Milling & Procurement links"
          />
          <CardBody className="space-y-3 text-xs leading-relaxed text-ink-secondary">
            {isMillingLinked ? (
              <Alert variant="info" title="Milling output category">
                <span className="inline-flex items-start gap-1.5">
                  <Cog className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                  <span>
                    Finished milling batches post <strong>{item.category}</strong> output into the
                    lowest-ID active item in this category (KG or QUINTAL required).
                  </span>
                </span>
              </Alert>
            ) : (
              <p>
                This item belongs to a non-milling-output category. Stock moves via manual Stock In,
                Stock Out, or Physical Stock Adjustments.
              </p>
            )}
            <p className="text-ink-muted">
              Linked milling batches and procurement references appear directly inside the movement
              history table below.
            </p>
          </CardBody>
        </Card>
      </div>

      {/* Transaction Ledger */}
      <Card>
        <CardHeader
          title="Stock Movement History"
          subtitle={`${transactions.length} immutable ledger ${transactions.length === 1 ? 'entry' : 'entries'}`}
          action={
            <div className="flex flex-wrap items-center gap-2">
              <select
                aria-label="Filter by type"
                value={txTypeFilter}
                onChange={(e) => setTxTypeFilter(e.target.value as TxTypeFilter)}
                className={selectClasses}
              >
                <option value="ALL">All Types</option>
                {TRANSACTION_TYPES.map((t) => (
                  <option key={t} value={t}>
                    {TRANSACTION_TYPE_LABELS[t]}
                  </option>
                ))}
              </select>
              <select
                aria-label="Filter by source"
                value={txRefFilter}
                onChange={(e) => setTxRefFilter(e.target.value as TxRefFilter)}
                className={selectClasses}
              >
                <option value="ALL">All Sources</option>
                {REFERENCE_TYPES.map((r) => (
                  <option key={r} value={r}>
                    {REFERENCE_TYPE_LABELS[r]}
                  </option>
                ))}
              </select>
              <input
                type="date"
                aria-label="Start date"
                value={txStartDate}
                onChange={(e) => setTxStartDate(e.target.value)}
                className={selectClasses}
              />
              <input
                type="date"
                aria-label="End date"
                value={txEndDate}
                onChange={(e) => setTxEndDate(e.target.value)}
                className={selectClasses}
              />
              {(txTypeFilter !== 'ALL' || txRefFilter !== 'ALL' || txStartDate || txEndDate) && (
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => {
                    setTxTypeFilter('ALL');
                    setTxRefFilter('ALL');
                    setTxStartDate('');
                    setTxEndDate('');
                  }}
                >
                  Clear
                </Button>
              )}
            </div>
          }
        />

        {txDateRangeInvalid && (
          <div className="px-5 pt-3 sm:px-6">
            <Alert variant="warning">
              Start date cannot be after end date. Adjust the date filter to view transactions.
            </Alert>
          </div>
        )}

        <InventoryTransactionsTable
          transactions={filteredTransactions}
          showItemColumn={false}
          unitByItemId={{ [item.id]: item.unitOfMeasurement }}
          emptyTitle="No matching movements"
          emptyDescription="Transactions for this item will appear here once stock changes occur."
        />
      </Card>

      {/* Modals */}
      <InventoryItemFormModal
        open={editOpen}
        mode="edit"
        item={item}
        onClose={() => setEditOpen(false)}
        onSaved={(saved) => {
          setEditOpen(false);
          setItem(saved);
          showToast({
            title: 'Inventory item updated',
            description: `${saved.itemCode} · ${saved.itemName} saved.`,
            variant: 'success',
          });
          void loadDetails();
        }}
      />

      <StockOperationModal
        open={stockModal.open}
        item={item}
        initialMode={stockModal.mode}
        onClose={() => setStockModal({ open: false, mode: 'STOCK_IN' })}
        onCompleted={handleStockUpdated}
      />

      <DeactivateInventoryDialog
        item={deactivateOpen ? item : null}
        onClose={() => setDeactivateOpen(false)}
        onDeactivated={(updated) => {
          setDeactivateOpen(false);
          showToast({
            title: 'Inventory item deactivated',
            description: `${updated.itemCode} removed from active inventory.`,
            variant: 'info',
          });
          navigate('/inventory');
        }}
      />
    </div>
  );
}
