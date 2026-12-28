import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  AlertTriangle,
  ArrowDownLeft,
  ArrowDownUp,
  ArrowUpRight,
  Boxes,
  ChevronLeft,
  ChevronRight,
  Eye,
  History,
  IndianRupee,
  PackageMinus,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  SlidersHorizontal,
  Trash2,
  X,
} from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import { getDashboardInventory } from '../api/dashboardApi';
import {
  getAllInventoryItems,
  getInventoryItemTransactions,
  getLowStockItems,
  getInventorySummaryReport,
  getTransactionsAcrossItems,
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
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { normalizeApiError } from '../lib/errors';
import { formatCount, formatCurrency, formatDateTime } from '../lib/format';
import type { DashboardInventoryDTO } from '../types/dashboard';
import {
  INVENTORY_CATEGORIES,
  INVENTORY_CATEGORY_LABELS,
  MILLING_LINKED_CATEGORIES,
  REFERENCE_TYPES,
  REFERENCE_TYPE_LABELS,
  TRANSACTION_TYPES,
  TRANSACTION_TYPE_LABELS,
  UNIT_OF_MEASUREMENT_OPTIONS,
  UNIT_SHORT_LABELS,
  formatStockQuantity,
  getStockHealthStatus,
  type InventoryCategory,
  type InventoryItem,
  type InventorySummary,
  type InventoryTransaction,
  type ReferenceType,
  type StockHealthStatus,
  type StockOperationMode,
  type StockUpdateResult,
  type TransactionType,
  type UnitOfMeasurement,
} from '../types/inventory';

type InventoryTab = 'items' | 'low-stock' | 'transactions';
type CategoryFilter = 'ALL' | InventoryCategory;
type StatusFilter = 'ALL' | StockHealthStatus;
type UnitFilter = 'ALL' | UnitOfMeasurement;
type ItemSortKey =
  | 'name_asc'
  | 'code_asc'
  | 'stock_desc'
  | 'stock_asc'
  | 'value_desc'
  | 'updated_desc';
type TxTypeFilter = 'ALL' | TransactionType;
type TxRefFilter = 'ALL' | ReferenceType;

const PAGE_SIZES = [10, 25, 50] as const;

const selectClasses =
  'h-9.5 rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink transition-colors hover:border-[#b7bfb5] focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

function normalizeTab(raw: string | null): InventoryTab {
  if (raw === 'low-stock' || raw === 'transactions') return raw;
  return 'items';
}

export default function InventoryPage() {
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  // Backend InventoryController restricts create/update/deactivate/stock ops to ADMIN & MANAGER
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER']);

  const [searchParams, setSearchParams] = useSearchParams();
  const activeTab = normalizeTab(searchParams.get('tab'));

  const [items, setItems] = useState<InventoryItem[]>([]);
  const [lowStockItems, setLowStockItems] = useState<InventoryItem[]>([]);
  const [summaryReport, setSummaryReport] = useState<InventorySummary | null>(null);
  const [dashboardStats, setDashboardStats] = useState<DashboardInventoryDTO | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Transactions state
  const [allTransactions, setAllTransactions] = useState<InventoryTransaction[]>([]);
  const [recentTransactions, setRecentTransactions] = useState<InventoryTransaction[]>([]);
  const [txLoading, setTxLoading] = useState(false);
  const [txError, setTxError] = useState<string | null>(null);
  const [txFailedCount, setTxFailedCount] = useState(0);
  const [dataVersion, setDataVersion] = useState(0);

  // Item filters
  const [searchInput, setSearchInput] = useState('');
  const debouncedSearch = useDebouncedValue(searchInput, 200);
  const [categoryFilter, setCategoryFilter] = useState<CategoryFilter>('ALL');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [unitFilter, setUnitFilter] = useState<UnitFilter>('ALL');
  const [sortBy, setSortBy] = useState<ItemSortKey>('name_asc');
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState<number>(10);

  // Transaction filters
  const [txSearchInput, setTxSearchInput] = useState('');
  const debouncedTxSearch = useDebouncedValue(txSearchInput, 200);
  const [txItemFilter, setTxItemFilter] = useState<string>('ALL');
  const [txTypeFilter, setTxTypeFilter] = useState<TxTypeFilter>('ALL');
  const [txRefFilter, setTxRefFilter] = useState<TxRefFilter>('ALL');
  const [txStartDate, setTxStartDate] = useState('');
  const [txEndDate, setTxEndDate] = useState('');
  const [txPage, setTxPage] = useState(1);
  const [txPageSize, setTxPageSize] = useState<number>(15);

  // Modals
  const [itemModal, setItemModal] = useState<{
    open: boolean;
    mode: 'create' | 'edit';
    item: InventoryItem | null;
  }>({ open: false, mode: 'create', item: null });
  const [stockModal, setStockModal] = useState<{
    open: boolean;
    item: InventoryItem | null;
    mode: StockOperationMode;
  }>({ open: false, item: null, mode: 'STOCK_IN' });
  const [deactivateTarget, setDeactivateTarget] = useState<InventoryItem | null>(null);

  const abortRef = useRef<AbortController | null>(null);
  const txAbortRef = useRef<AbortController | null>(null);
  const lastTxKeyRef = useRef<string | null>(null);

  function setTab(next: InventoryTab) {
    setSearchParams((prev) => {
      const updated = new URLSearchParams(prev);
      if (next === 'items') updated.delete('tab');
      else updated.set('tab', next);
      return updated;
    });
  }

  const fetchInventoryData = useCallback(async (options?: { showSpinner?: boolean }) => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    if (options?.showSpinner) setRefreshing(true);
    else setLoading(true);
    setError(null);

    try {
      const [allRows, lowRows, summary, dashStats] = await Promise.all([
        getAllInventoryItems(controller.signal),
        getLowStockItems(controller.signal),
        getInventorySummaryReport(controller.signal).catch(() => null),
        getDashboardInventory(undefined, controller.signal).catch(() => null),
      ]);

      if (!controller.signal.aborted) {
        setItems(allRows);
        setLowStockItems(lowRows);
        setSummaryReport(summary);
        setDashboardStats(dashStats);
        setDataVersion((v) => v + 1);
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
  }, []);

  useEffect(() => {
    void fetchInventoryData();
    return () => abortRef.current?.abort();
  }, [fetchInventoryData]);

  // Load transactions across active items (or for a single selected item)
  const fetchTransactions = useCallback(
    async (sourceItems: InventoryItem[], itemFilterId: string) => {
      txAbortRef.current?.abort();
      const controller = new AbortController();
      txAbortRef.current = controller;

      setTxLoading(true);
      setTxError(null);
      setTxFailedCount(0);

      try {
        if (itemFilterId !== 'ALL') {
          const single = await getInventoryItemTransactions(itemFilterId, controller.signal);
          if (!controller.signal.aborted) {
            setAllTransactions(single);
          }
        } else {
          const { transactions, failedItemCount } = await getTransactionsAcrossItems(
            sourceItems,
            controller.signal,
          );
          if (!controller.signal.aborted) {
            setAllTransactions(transactions);
            setRecentTransactions(transactions.slice(0, 5));
            setTxFailedCount(failedItemCount);
          }
        }
      } catch (err) {
        if (axios.isCancel(err) || controller.signal.aborted) return;
        setTxError(normalizeApiError(err).message);
      } finally {
        if (!controller.signal.aborted) setTxLoading(false);
      }
    },
    [],
  );

  // Trigger transaction load once inventory items are fetched or filter/version changes
  useEffect(() => {
    if (loading || error) return;
    const queryKey = `${dataVersion}:${txItemFilter}`;
    if (lastTxKeyRef.current === queryKey) return;
    lastTxKeyRef.current = queryKey;
    void fetchTransactions(items, txItemFilter);
    return () => {
      txAbortRef.current?.abort();
      if (lastTxKeyRef.current === queryKey) {
        lastTxKeyRef.current = null;
      }
    };
  }, [loading, error, items, dataVersion, txItemFilter, fetchTransactions]);

  const unitByItemId = useMemo(() => {
    const map: Record<number, UnitOfMeasurement> = {};
    for (const item of items) {
      map[item.id] = item.unitOfMeasurement;
    }
    return map;
  }, [items]);

  // Stock totals grouped cleanly by unit (avoid misleadingly summing KG + BAG + PIECE)
  const stockByUnit = useMemo(() => {
    const totals = new Map<UnitOfMeasurement, number>();
    for (const item of items) {
      const prev = totals.get(item.unitOfMeasurement) ?? 0;
      totals.set(item.unitOfMeasurement, prev + Number(item.currentStock ?? 0));
    }
    return Array.from(totals.entries());
  }, [items]);

  // Category distribution from actual active items
  const categoryDistribution = useMemo(() => {
    const map = new Map<
      InventoryCategory,
      { category: InventoryCategory; itemCount: number; totalValue: number; lowCount: number }
    >();
    for (const item of items) {
      const current = map.get(item.category) ?? {
        category: item.category,
        itemCount: 0,
        totalValue: 0,
        lowCount: 0,
      };
      current.itemCount += 1;
      current.totalValue += Number(item.stockValue ?? 0);
      if (getStockHealthStatus(item) === 'LOW_STOCK' || getStockHealthStatus(item) === 'OUT_OF_STOCK') {
        current.lowCount += 1;
      }
      map.set(item.category, current);
    }
    return Array.from(map.values()).sort((a, b) => b.totalValue - a.totalValue || b.itemCount - a.itemCount);
  }, [items]);

  const totalCategoryValue = useMemo(
    () => categoryDistribution.reduce((sum, c) => sum + c.totalValue, 0),
    [categoryDistribution],
  );

  // Derived counts for KPI transparency
  const outOfStockCount = useMemo(
    () =>
      dashboardStats?.outOfStockCount ??
      items.filter((i) => Number(i.currentStock ?? 0) <= 0).length,
    [dashboardStats, items],
  );
  const lowStockCount = useMemo(
    () => summaryReport?.lowStockItemsCount ?? lowStockItems.length,
    [summaryReport, lowStockItems],
  );
  const totalItemsCount = summaryReport?.totalItems ?? dashboardStats?.totalItems ?? items.length;
  const totalStockValue = useMemo(() => {
    if (summaryReport?.totalStockValue !== undefined && summaryReport?.totalStockValue !== null) {
      return summaryReport.totalStockValue;
    }
    return items.reduce((sum, i) => sum + Number(i.stockValue ?? 0), 0);
  }, [summaryReport, items]);

  // Filtered + sorted items
  const filteredItems = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase();
    const list = items.filter((item) => {
      if (categoryFilter !== 'ALL' && item.category !== categoryFilter) return false;
      if (unitFilter !== 'ALL' && item.unitOfMeasurement !== unitFilter) return false;
      if (statusFilter !== 'ALL' && getStockHealthStatus(item) !== statusFilter) return false;
      if (q) {
        const matchName = item.itemName.toLowerCase().includes(q);
        const matchCode = item.itemCode.toLowerCase().includes(q);
        if (!matchName && !matchCode) return false;
      }
      return true;
    });

    return [...list].sort((a, b) => {
      switch (sortBy) {
        case 'code_asc':
          return a.itemCode.localeCompare(b.itemCode);
        case 'stock_desc':
          return Number(b.currentStock) - Number(a.currentStock);
        case 'stock_asc':
          return Number(a.currentStock) - Number(b.currentStock);
        case 'value_desc':
          return Number(b.stockValue) - Number(a.stockValue);
        case 'updated_desc':
          return b.updatedAt.localeCompare(a.updatedAt);
        case 'name_asc':
        default:
          return a.itemName.localeCompare(b.itemName);
      }
    });
  }, [items, debouncedSearch, categoryFilter, unitFilter, statusFilter, sortBy]);

  const totalPages = Math.max(1, Math.ceil(filteredItems.length / pageSize));
  const safePage = Math.min(page, totalPages);
  const paginatedItems = useMemo(() => {
    const start = (safePage - 1) * pageSize;
    return filteredItems.slice(start, start + pageSize);
  }, [filteredItems, safePage, pageSize]);

  const txDateRangeInvalid = Boolean(txStartDate && txEndDate && txStartDate > txEndDate);

  // Filtered transactions
  const filteredTransactions = useMemo(() => {
    if (txDateRangeInvalid) return [];
    const q = debouncedTxSearch.trim().toLowerCase();
    return allTransactions.filter((tx) => {
      if (txTypeFilter !== 'ALL' && tx.transactionType !== txTypeFilter) return false;
      if (txRefFilter !== 'ALL' && tx.referenceType !== txRefFilter) return false;
      if (txStartDate && tx.transactionDate.slice(0, 10) < txStartDate) return false;
      if (txEndDate && tx.transactionDate.slice(0, 10) > txEndDate) return false;
      if (q) {
        const matchName = tx.itemName.toLowerCase().includes(q);
        const matchCode = tx.itemCode.toLowerCase().includes(q);
        const matchNotes = tx.notes?.toLowerCase().includes(q) ?? false;
        const matchRef = tx.referenceId ? String(tx.referenceId).includes(q) : false;
        const matchId = String(tx.id).includes(q);
        if (!matchName && !matchCode && !matchNotes && !matchRef && !matchId) return false;
      }
      return true;
    });
  }, [
    allTransactions,
    debouncedTxSearch,
    txTypeFilter,
    txRefFilter,
    txStartDate,
    txEndDate,
    txDateRangeInvalid,
  ]);

  const txTotalPages = Math.max(1, Math.ceil(filteredTransactions.length / txPageSize));
  const safeTxPage = Math.min(txPage, txTotalPages);
  const paginatedTransactions = useMemo(() => {
    const start = (safeTxPage - 1) * txPageSize;
    return filteredTransactions.slice(start, start + txPageSize);
  }, [filteredTransactions, safeTxPage, txPageSize]);

  const hasActiveItemFilters = Boolean(
    searchInput.trim() || categoryFilter !== 'ALL' || statusFilter !== 'ALL' || unitFilter !== 'ALL',
  );
  const hasActiveTxFilters = Boolean(
    txSearchInput.trim() ||
      txItemFilter !== 'ALL' ||
      txTypeFilter !== 'ALL' ||
      txRefFilter !== 'ALL' ||
      txStartDate ||
      txEndDate,
  );

  function clearItemFilters() {
    setSearchInput('');
    setCategoryFilter('ALL');
    setStatusFilter('ALL');
    setUnitFilter('ALL');
    setPage(1);
  }

  function clearTxFilters() {
    setTxSearchInput('');
    setTxItemFilter('ALL');
    setTxTypeFilter('ALL');
    setTxRefFilter('ALL');
    setTxStartDate('');
    setTxEndDate('');
    setTxPage(1);
  }

  function handleItemSaved(saved: InventoryItem, mode: 'create' | 'edit') {
    setItemModal({ open: false, mode: 'create', item: null });
    showToast({
      title: mode === 'create' ? 'Inventory item created' : 'Inventory item updated',
      description: `${saved.itemCode} · ${saved.itemName} (${formatStockQuantity(saved.currentStock, saved.unitOfMeasurement)})`,
      variant: 'success',
    });
    void fetchInventoryData({ showSpinner: true });
  }

  function handleStockUpdated(result: StockUpdateResult, mode: StockOperationMode) {
    setStockModal({ open: false, item: null, mode: 'STOCK_IN' });
    const label =
      mode === 'STOCK_IN' ? 'Stock added' : mode === 'STOCK_OUT' ? 'Stock reduced' : 'Stock adjusted';
    showToast({
      title: label,
      description: `${result.item.itemCode}: ${formatStockQuantity(result.previousStock, result.item.unitOfMeasurement)} → ${formatStockQuantity(result.item.currentStock, result.item.unitOfMeasurement)}`,
      variant: 'success',
    });
    void fetchInventoryData({ showSpinner: true });
  }

  function handleItemDeactivated(updated: InventoryItem) {
    setDeactivateTarget(null);
    showToast({
      title: 'Inventory item deactivated',
      description: `${updated.itemCode} · ${updated.itemName} removed from active inventory.`,
      variant: 'info',
    });
    void fetchInventoryData({ showSpinner: true });
  }

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">
            Mill Operations
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink">Inventory Management</h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Monitor stock balances, low-stock alerts, milling output receipts, and audited stock movements.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <Button
            variant="outline"
            size="sm"
            onClick={() => void fetchInventoryData({ showSpinner: true })}
            isLoading={refreshing}
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && (
            <Button
              variant="primary"
              size="sm"
              onClick={() => setItemModal({ open: true, mode: 'create', item: null })}
            >
              <Plus className="h-4 w-4" />
              New Inventory Item
            </Button>
          )}
        </div>
      </div>

      {/* Role notice for read-only staff */}
      {!canWrite && (
        <Alert variant="info" title="Read-only inventory access">
          Creating items, editing master data, deactivating items, and performing stock movements
          require <strong>ADMIN</strong> or <strong>MANAGER</strong> permissions.
        </Alert>
      )}

      {/* KPI Dashboard Cards */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Active Items
              </p>
              {loading ? (
                <Skeleton className="mt-2 h-7 w-20" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCount(totalItemsCount)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                {categoryDistribution.length} active categories
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-brand-soft text-brand">
              <Boxes className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Inventory Value
              </p>
              {loading ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCurrency(totalStockValue)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                Based on current unit cost (INR)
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
                Low Stock Items
              </p>
              {loading ? (
                <Skeleton className="mt-2 h-7 w-16" />
              ) : (
                <p
                  className={`mt-1.5 tabular-nums text-2xl font-bold ${
                    lowStockCount > 0 ? 'text-warning' : 'text-ink'
                  }`}
                >
                  {formatCount(lowStockCount)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                At or below minimum reorder level
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-amber-200 bg-warning-soft text-warning">
              <AlertTriangle className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Out of Stock
              </p>
              {loading ? (
                <Skeleton className="mt-2 h-7 w-16" />
              ) : (
                <p
                  className={`mt-1.5 tabular-nums text-2xl font-bold ${
                    outOfStockCount > 0 ? 'text-danger' : 'text-ink'
                  }`}
                >
                  {formatCount(outOfStockCount)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                Zero quantity currently on hand
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-red-200 bg-danger-soft text-danger">
              <PackageMinus className="h-5 w-5" />
            </div>
          </div>
        </Card>
      </div>

      {/* Category Distribution + Stock by Unit + Recent Transactions */}
      {!error && (
        <div className="grid gap-5 lg:grid-cols-3">
          {/* Category Distribution */}
          <Card className="lg:col-span-2">
            <CardHeader
              title="Stock Distribution by Category"
              subtitle="Live count and INR valuation grouped by backend category."
            />
            <CardBody>
              {loading ? (
                <div className="space-y-3">
                  {Array.from({ length: 4 }).map((_, i) => (
                    <Skeleton key={i} className="h-8 w-full" />
                  ))}
                </div>
              ) : categoryDistribution.length === 0 ? (
                <p className="py-4 text-center text-xs text-ink-muted">
                  No active inventory items yet.
                </p>
              ) : (
                <div className="space-y-3">
                  {categoryDistribution.map((entry) => {
                    const share =
                      totalCategoryValue > 0
                        ? (entry.totalValue / totalCategoryValue) * 100
                        : 0;
                    const isMilling = MILLING_LINKED_CATEGORIES.has(entry.category);
                    return (
                      <div key={entry.category} className="space-y-1.5">
                        <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              onClick={() => {
                                setCategoryFilter(entry.category);
                                setPage(1);
                                setTab('items');
                              }}
                              className="cursor-pointer font-semibold text-ink hover:text-brand"
                            >
                              {INVENTORY_CATEGORY_LABELS[entry.category] ?? entry.category}
                            </button>
                            <span className="text-ink-muted">
                              {entry.itemCount} {entry.itemCount === 1 ? 'item' : 'items'}
                            </span>
                            {isMilling && <Badge variant="brand">Milling</Badge>}
                            {entry.lowCount > 0 && (
                              <Badge variant="warning">{entry.lowCount} low</Badge>
                            )}
                          </div>
                          <span className="tabular-nums font-semibold text-ink">
                            {formatCurrency(entry.totalValue)}
                          </span>
                        </div>
                        <div className="h-2 w-full overflow-hidden rounded-full bg-canvas">
                          <div
                            className={`h-full rounded-full transition-all duration-300 ${
                              isMilling ? 'bg-brand' : 'bg-amber-500'
                            }`}
                            style={{ width: `${Math.max(share, entry.itemCount > 0 ? 3 : 0)}%` }}
                          />
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}

              {/* Stock Totals by Unit (avoids summing incompatible units) */}
              {!loading && stockByUnit.length > 0 && (
                <div className="mt-5 flex flex-wrap items-center gap-2 border-t border-line pt-4">
                  <span className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                    Stock by Unit:
                  </span>
                  {stockByUnit.map(([unit, total]) => (
                    <Badge key={unit} variant="neutral">
                      <span className="tabular-nums font-bold text-ink">
                        {formatStockQuantity(total, unit)}
                      </span>
                    </Badge>
                  ))}
                </div>
              )}
            </CardBody>
          </Card>

          {/* Recent Transactions Summary */}
          <Card>
            <CardHeader
              title="Recent Movements"
              subtitle="Latest across active items"
              action={
                <Button variant="ghost" size="sm" onClick={() => setTab('transactions')}>
                  View all
                </Button>
              }
            />
            <CardBody className="p-0">
              {txLoading && recentTransactions.length === 0 ? (
                <div className="space-y-3 p-5">
                  {Array.from({ length: 4 }).map((_, i) => (
                    <Skeleton key={i} className="h-10 w-full" />
                  ))}
                </div>
              ) : recentTransactions.length === 0 ? (
                <div className="px-5 py-8 text-center text-xs text-ink-muted">
                  No stock movements recorded yet.
                </div>
              ) : (
                <div className="divide-y divide-line">
                  {recentTransactions.map((tx) => {
                    const unit = unitByItemId[tx.inventoryItemId];
                    const sign =
                      tx.transactionType === 'STOCK_IN'
                        ? '+'
                        : tx.transactionType === 'STOCK_OUT'
                          ? '-'
                          : 'Δ ';
                    const color =
                      tx.transactionType === 'STOCK_IN'
                        ? 'text-success'
                        : tx.transactionType === 'STOCK_OUT'
                          ? 'text-danger'
                          : 'text-info';
                    return (
                      <Link
                        key={tx.id}
                        to={`/inventory/${tx.inventoryItemId}`}
                        className="flex items-center justify-between gap-3 px-5 py-3 transition-colors hover:bg-surface-subtle"
                      >
                        <div className="min-w-0">
                          <p className="truncate text-xs font-semibold text-ink">{tx.itemName}</p>
                          <p className="mt-0.5 text-[11px] text-ink-muted">
                            {TRANSACTION_TYPE_LABELS[tx.transactionType]} ·{' '}
                            {REFERENCE_TYPE_LABELS[tx.referenceType]}
                            {tx.referenceId ? ` #${tx.referenceId}` : ''}
                          </p>
                          <p className="text-[11px] text-ink-muted/80">
                            {formatDateTime(tx.transactionDate)}
                          </p>
                        </div>
                        <span className={`shrink-0 text-xs font-bold tabular-nums ${color}`}>
                          {sign}
                          {formatStockQuantity(tx.quantity, unit)}
                        </span>
                      </Link>
                    );
                  })}
                </div>
              )}
            </CardBody>
          </Card>
        </div>
      )}

      {/* Main Content Card with Tabs */}
      {error ? (
        <Card className="p-6">
          <ErrorState
            title="Could not load inventory"
            message={error}
            onRetry={() => void fetchInventoryData()}
          />
        </Card>
      ) : (
        <Card>
          {/* Tab Header */}
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-5 pt-3 sm:px-6">
            <div className="flex items-center gap-1 overflow-x-auto">
              {(
                [
                  { id: 'items', label: 'Inventory Items', count: items.length },
                  { id: 'low-stock', label: 'Low Stock', count: lowStockItems.length },
                  { id: 'transactions', label: 'Transactions', count: allTransactions.length },
                ] as { id: InventoryTab; label: string; count: number }[]
              ).map((tab) => {
                const active = activeTab === tab.id;
                return (
                  <button
                    key={tab.id}
                    type="button"
                    onClick={() => setTab(tab.id)}
                    className={[
                      'inline-flex cursor-pointer items-center gap-2 border-b-2 px-3.5 py-3 text-sm font-semibold whitespace-nowrap transition-colors',
                      active
                        ? 'border-brand text-brand'
                        : 'border-transparent text-ink-muted hover:text-ink',
                    ].join(' ')}
                  >
                    {tab.id === 'transactions' && <History className="h-3.5 w-3.5" />}
                    {tab.id === 'low-stock' && <AlertTriangle className="h-3.5 w-3.5" />}
                    {tab.id === 'items' && <Boxes className="h-3.5 w-3.5" />}
                    {tab.label}
                    <span
                      className={`rounded-full px-2 py-0.5 text-[11px] tabular-nums ${
                        active ? 'bg-brand-soft text-brand-dark' : 'bg-canvas text-ink-muted'
                      }`}
                    >
                      {tab.count}
                    </span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* TAB 1: ITEMS */}
          {activeTab === 'items' && (
            <>
              {/* Filter Bar */}
              <div className="flex flex-wrap items-center gap-2.5 border-b border-line bg-surface-subtle/60 px-5 py-3.5 sm:px-6">
                <div className="relative min-w-[220px] flex-1">
                  <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                  <input
                    type="text"
                    placeholder="Search by item name or code…"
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
                  aria-label="Filter by category"
                  value={categoryFilter}
                  onChange={(e) => {
                    setCategoryFilter(e.target.value as CategoryFilter);
                    setPage(1);
                  }}
                  className={selectClasses}
                >
                  <option value="ALL">All Categories</option>
                  {INVENTORY_CATEGORIES.map((cat) => (
                    <option key={cat} value={cat}>
                      {INVENTORY_CATEGORY_LABELS[cat]}
                    </option>
                  ))}
                </select>

                <select
                  aria-label="Filter by stock status"
                  value={statusFilter}
                  onChange={(e) => {
                    setStatusFilter(e.target.value as StatusFilter);
                    setPage(1);
                  }}
                  className={selectClasses}
                >
                  <option value="ALL">All Statuses</option>
                  <option value="IN_STOCK">In Stock</option>
                  <option value="LOW_STOCK">Low Stock</option>
                  <option value="OUT_OF_STOCK">Out of Stock</option>
                  <option value="OVER_MAX">Above Max</option>
                </select>

                <select
                  aria-label="Filter by unit"
                  value={unitFilter}
                  onChange={(e) => {
                    setUnitFilter(e.target.value as UnitFilter);
                    setPage(1);
                  }}
                  className={selectClasses}
                >
                  <option value="ALL">All Units</option>
                  {UNIT_OF_MEASUREMENT_OPTIONS.map((unit) => (
                    <option key={unit} value={unit}>
                      {unit}
                    </option>
                  ))}
                </select>

                <div className="inline-flex items-center gap-1.5">
                  <ArrowDownUp className="h-3.5 w-3.5 text-ink-muted" />
                  <select
                    aria-label="Sort inventory items"
                    value={sortBy}
                    onChange={(e) => setSortBy(e.target.value as ItemSortKey)}
                    className={selectClasses}
                  >
                    <option value="name_asc">Name (A–Z)</option>
                    <option value="code_asc">Item Code</option>
                    <option value="stock_desc">Stock (High–Low)</option>
                    <option value="stock_asc">Stock (Low–High)</option>
                    <option value="value_desc">Value (High–Low)</option>
                    <option value="updated_desc">Recently Updated</option>
                  </select>
                </div>

                {hasActiveItemFilters && (
                  <Button variant="ghost" size="sm" onClick={clearItemFilters}>
                    Clear filters
                  </Button>
                )}
              </div>

              {loading ? (
                <div className="space-y-3 p-5">
                  {Array.from({ length: 6 }).map((_, i) => (
                    <Skeleton key={i} className="h-14 w-full" />
                  ))}
                </div>
              ) : filteredItems.length === 0 ? (
                <EmptyState
                  icon={Boxes}
                  title={hasActiveItemFilters ? 'No items match filters' : 'No inventory items yet'}
                  description={
                    hasActiveItemFilters
                      ? 'Try adjusting or clearing your search, category, status, or unit filters.'
                      : 'Create your first inventory item to begin tracking rice mill stock and movements.'
                  }
                  action={
                    hasActiveItemFilters ? (
                      <Button variant="outline" size="sm" onClick={clearItemFilters}>
                        Clear Filters
                      </Button>
                    ) : canWrite ? (
                      <Button
                        variant="primary"
                        size="sm"
                        onClick={() => setItemModal({ open: true, mode: 'create', item: null })}
                      >
                        <Plus className="h-4 w-4" />
                        New Inventory Item
                      </Button>
                    ) : undefined
                  }
                />
              ) : (
                <>
                  <div className="overflow-x-auto">
                    <table className="w-full min-w-[920px] border-collapse text-left text-sm">
                      <thead>
                        <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                          <th className="px-5 py-3">Item</th>
                          <th className="px-4 py-3">Category</th>
                          <th className="px-4 py-3 text-right">Current Stock</th>
                          <th className="px-4 py-3">Min / Max Level</th>
                          <th className="px-4 py-3 text-right">Unit Cost</th>
                          <th className="px-4 py-3 text-right">Stock Value</th>
                          <th className="px-4 py-3">Status</th>
                          <th className="px-5 py-3 text-right">Actions</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {paginatedItems.map((item) => (
                          <tr key={item.id} className="transition-colors hover:bg-surface-subtle/70">
                            <td className="px-5 py-3.5">
                              <Link
                                to={`/inventory/${item.id}`}
                                className="font-semibold text-ink hover:text-brand"
                              >
                                {item.itemName}
                              </Link>
                              <div className="mt-0.5 flex items-center gap-2 font-mono text-[11px] text-ink-muted">
                                <span>{item.itemCode}</span>
                                <span>·</span>
                                <span className="font-sans">{item.unitOfMeasurement}</span>
                              </div>
                            </td>

                            <td className="px-4 py-3.5 whitespace-nowrap">
                              <CategoryBadge category={item.category} />
                            </td>

                            <td className="px-4 py-3.5 text-right font-bold whitespace-nowrap tabular-nums text-ink">
                              {formatStockQuantity(item.currentStock, item.unitOfMeasurement)}
                            </td>

                            <td className="px-4 py-3.5">
                              <StockLevelBar item={item} compact />
                            </td>

                            <td className="px-4 py-3.5 text-right text-xs whitespace-nowrap tabular-nums text-ink-secondary">
                              {formatCurrency(item.unitCost)} /{' '}
                              {UNIT_SHORT_LABELS[item.unitOfMeasurement]}
                            </td>

                            <td className="px-4 py-3.5 text-right text-xs font-semibold whitespace-nowrap tabular-nums text-ink">
                              {formatCurrency(item.stockValue)}
                            </td>

                            <td className="px-4 py-3.5 whitespace-nowrap">
                              <StockStatusBadge item={item} />
                            </td>

                            <td className="px-5 py-3.5 whitespace-nowrap">
                              <div className="flex items-center justify-end gap-1">
                                <Link
                                  to={`/inventory/${item.id}`}
                                  className="rounded-lg p-1.5 text-ink-muted transition-colors hover:bg-canvas hover:text-brand"
                                  title="View item details"
                                >
                                  <Eye className="h-4 w-4" />
                                </Link>
                                {canWrite && (
                                  <>
                                    <button
                                      type="button"
                                      onClick={() =>
                                        setStockModal({ open: true, item, mode: 'STOCK_IN' })
                                      }
                                      className="cursor-pointer rounded-lg p-1.5 text-success transition-colors hover:bg-success-soft"
                                      title="Stock In"
                                    >
                                      <ArrowDownLeft className="h-4 w-4" />
                                    </button>
                                    <button
                                      type="button"
                                      onClick={() =>
                                        setStockModal({ open: true, item, mode: 'STOCK_OUT' })
                                      }
                                      className="cursor-pointer rounded-lg p-1.5 text-danger transition-colors hover:bg-danger-soft"
                                      title="Stock Out"
                                    >
                                      <ArrowUpRight className="h-4 w-4" />
                                    </button>
                                    <button
                                      type="button"
                                      onClick={() =>
                                        setStockModal({ open: true, item, mode: 'ADJUSTMENT' })
                                      }
                                      className="cursor-pointer rounded-lg p-1.5 text-info transition-colors hover:bg-info-soft"
                                      title="Adjust Stock"
                                    >
                                      <SlidersHorizontal className="h-4 w-4" />
                                    </button>
                                    <button
                                      type="button"
                                      onClick={() =>
                                        setItemModal({ open: true, mode: 'edit', item })
                                      }
                                      className="cursor-pointer rounded-lg p-1.5 text-ink-muted transition-colors hover:bg-canvas hover:text-ink"
                                      title="Edit item"
                                    >
                                      <Pencil className="h-4 w-4" />
                                    </button>
                                    <button
                                      type="button"
                                      onClick={() => setDeactivateTarget(item)}
                                      className="cursor-pointer rounded-lg p-1.5 text-ink-muted transition-colors hover:bg-danger-soft hover:text-danger"
                                      title="Deactivate item"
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

                  {/* Pagination Footer */}
                  <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line bg-surface-subtle/50 px-5 py-3 text-xs text-ink-muted sm:px-6">
                    <div className="flex items-center gap-2">
                      <span>
                        Showing{' '}
                        <strong className="tabular-nums text-ink">
                          {(safePage - 1) * pageSize + 1}–
                          {Math.min(safePage * pageSize, filteredItems.length)}
                        </strong>{' '}
                        of <strong className="tabular-nums text-ink">{filteredItems.length}</strong>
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
            </>
          )}

          {/* TAB 2: LOW STOCK */}
          {activeTab === 'low-stock' && (
            <>
              {loading ? (
                <div className="space-y-3 p-5">
                  {Array.from({ length: 4 }).map((_, i) => (
                    <Skeleton key={i} className="h-14 w-full" />
                  ))}
                </div>
              ) : lowStockItems.length === 0 ? (
                <EmptyState
                  icon={AlertTriangle}
                  title="All inventory items are above minimum stock"
                  description="No active items are currently at or below their configured reorder threshold."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full min-w-[760px] border-collapse text-left text-sm">
                    <thead>
                      <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                        <th className="px-5 py-3">Item</th>
                        <th className="px-4 py-3">Category</th>
                        <th className="px-4 py-3 text-right">Current Stock</th>
                        <th className="px-4 py-3 text-right">Minimum Level</th>
                        <th className="px-4 py-3 text-right">Shortfall</th>
                        <th className="px-4 py-3">Status</th>
                        <th className="px-5 py-3 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {lowStockItems.map((item) => {
                        const shortfall = Math.max(
                          0,
                          Number(item.minimumStockLevel) - Number(item.currentStock),
                        );
                        return (
                          <tr key={item.id} className="hover:bg-surface-subtle/70">
                            <td className="px-5 py-3.5">
                              <Link
                                to={`/inventory/${item.id}`}
                                className="font-semibold text-ink hover:text-brand"
                              >
                                {item.itemName}
                              </Link>
                              <div className="font-mono text-[11px] text-ink-muted">
                                {item.itemCode}
                              </div>
                            </td>
                            <td className="px-4 py-3.5">
                              <CategoryBadge category={item.category} />
                            </td>
                            <td className="px-4 py-3.5 text-right font-bold tabular-nums text-danger">
                              {formatStockQuantity(item.currentStock, item.unitOfMeasurement)}
                            </td>
                            <td className="px-4 py-3.5 text-right tabular-nums text-ink-secondary">
                              {formatStockQuantity(item.minimumStockLevel, item.unitOfMeasurement)}
                            </td>
                            <td className="px-4 py-3.5 text-right tabular-nums font-semibold text-warning">
                              {shortfall > 0
                                ? formatStockQuantity(shortfall, item.unitOfMeasurement)
                                : 'At reorder point'}
                            </td>
                            <td className="px-4 py-3.5">
                              <StockStatusBadge item={item} />
                            </td>
                            <td className="px-5 py-3.5 text-right whitespace-nowrap">
                              <div className="flex items-center justify-end gap-2">
                                <Link to={`/inventory/${item.id}`}>
                                  <Button variant="outline" size="sm">
                                    View
                                  </Button>
                                </Link>
                                {canWrite && (
                                  <Button
                                    variant="primary"
                                    size="sm"
                                    onClick={() =>
                                      setStockModal({ open: true, item, mode: 'STOCK_IN' })
                                    }
                                  >
                                    <ArrowDownLeft className="h-3.5 w-3.5" />
                                    Restock
                                  </Button>
                                )}
                              </div>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}

          {/* TAB 3: TRANSACTIONS */}
          {activeTab === 'transactions' && (
            <>
              <div className="space-y-3 border-b border-line bg-surface-subtle/60 px-5 py-3.5 sm:px-6">
                <div className="flex flex-wrap items-center gap-2.5">
                  <div className="relative min-w-[200px] flex-1">
                    <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                    <input
                      type="text"
                      placeholder="Search item, notes, or ref ID…"
                      value={txSearchInput}
                      onChange={(e) => {
                        setTxSearchInput(e.target.value);
                        setTxPage(1);
                      }}
                      className="h-9.5 w-full rounded-lg border border-line-strong bg-white pr-8 pl-9 text-xs text-ink placeholder:text-ink-muted/75 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
                    />
                  </div>

                  <select
                    aria-label="Filter transactions by item"
                    value={txItemFilter}
                    onChange={(e) => {
                      setTxItemFilter(e.target.value);
                      setTxPage(1);
                    }}
                    className={selectClasses}
                  >
                    <option value="ALL">All Active Items</option>
                    {items.map((item) => (
                      <option key={item.id} value={String(item.id)}>
                        {item.itemName} ({item.itemCode})
                      </option>
                    ))}
                  </select>

                  <select
                    aria-label="Filter by transaction type"
                    value={txTypeFilter}
                    onChange={(e) => {
                      setTxTypeFilter(e.target.value as TxTypeFilter);
                      setTxPage(1);
                    }}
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
                    aria-label="Filter by reference type"
                    value={txRefFilter}
                    onChange={(e) => {
                      setTxRefFilter(e.target.value as TxRefFilter);
                      setTxPage(1);
                    }}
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
                    onChange={(e) => {
                      setTxStartDate(e.target.value);
                      setTxPage(1);
                    }}
                    className={selectClasses}
                  />
                  <input
                    type="date"
                    aria-label="End date"
                    value={txEndDate}
                    onChange={(e) => {
                      setTxEndDate(e.target.value);
                      setTxPage(1);
                    }}
                    className={selectClasses}
                  />

                  {hasActiveTxFilters && (
                    <Button variant="ghost" size="sm" onClick={clearTxFilters}>
                      Clear
                    </Button>
                  )}
                </div>

                <p className="text-[11px] text-ink-muted">
                  Aggregated from per-item ledger endpoints across active items. Deactivated items’
                  historical movements remain accessible directly by item ID.
                </p>

                {txDateRangeInvalid && (
                  <Alert variant="warning">
                    Start date cannot be after end date. Adjust the date filter to view transactions.
                  </Alert>
                )}
                {txFailedCount > 0 && (
                  <Alert variant="warning">
                    Failed to load transactions for {txFailedCount} item(s). Showing partial results.
                  </Alert>
                )}
                {txError && (
                  <Alert variant="error" title="Could not load transactions">
                    {txError}
                  </Alert>
                )}
              </div>

              <InventoryTransactionsTable
                transactions={paginatedTransactions}
                loading={txLoading}
                unitByItemId={unitByItemId}
                emptyTitle={
                  hasActiveTxFilters ? 'No matching transactions' : 'No stock movements yet'
                }
                emptyDescription={
                  hasActiveTxFilters
                    ? 'Try clearing or widening your transaction filters.'
                    : 'Stock-in, stock-out, adjustment, and milling output postings will appear here.'
                }
              />

              {!txLoading && filteredTransactions.length > 0 && (
                <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line bg-surface-subtle/50 px-5 py-3 text-xs text-ink-muted sm:px-6">
                  <div className="flex items-center gap-2">
                    <span>
                      Showing{' '}
                      <strong className="tabular-nums text-ink">
                        {(safeTxPage - 1) * txPageSize + 1}–
                        {Math.min(safeTxPage * txPageSize, filteredTransactions.length)}
                      </strong>{' '}
                      of{' '}
                      <strong className="tabular-nums text-ink">
                        {filteredTransactions.length}
                      </strong>
                    </span>
                    <select
                      aria-label="Transactions per page"
                      value={txPageSize}
                      onChange={(e) => {
                        setTxPageSize(Number(e.target.value));
                        setTxPage(1);
                      }}
                      className="h-7.5 rounded-md border border-line-strong bg-white px-2 text-xs text-ink"
                    >
                      {[15, 30, 50].map((s) => (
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
                      disabled={safeTxPage <= 1}
                      onClick={() => setTxPage((p) => Math.max(1, p - 1))}
                    >
                      <ChevronLeft className="h-3.5 w-3.5" />
                      Prev
                    </Button>
                    <span className="px-2 tabular-nums font-medium text-ink">
                      Page {safeTxPage} / {txTotalPages}
                    </span>
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={safeTxPage >= txTotalPages}
                      onClick={() => setTxPage((p) => Math.min(txTotalPages, p + 1))}
                    >
                      Next
                      <ChevronRight className="h-3.5 w-3.5" />
                    </Button>
                  </div>
                </div>
              )}
            </>
          )}
        </Card>
      )}

      {/* Modals */}
      <InventoryItemFormModal
        open={itemModal.open}
        mode={itemModal.mode}
        item={itemModal.item}
        onClose={() => setItemModal({ open: false, mode: 'create', item: null })}
        onSaved={handleItemSaved}
      />

      <StockOperationModal
        open={stockModal.open}
        item={stockModal.item}
        initialMode={stockModal.mode}
        onClose={() => setStockModal({ open: false, item: null, mode: 'STOCK_IN' })}
        onCompleted={handleStockUpdated}
      />

      <DeactivateInventoryDialog
        item={deactivateTarget}
        onClose={() => setDeactivateTarget(null)}
        onDeactivated={handleItemDeactivated}
      />
    </div>
  );
}
