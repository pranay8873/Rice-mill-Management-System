import { ArrowUpRight, History } from 'lucide-react';
import { Link } from 'react-router-dom';
import { formatCurrency, formatDateTime } from '../../lib/format';
import {
  formatStockQuantity,
  type InventoryTransaction,
  type UnitOfMeasurement,
} from '../../types/inventory';
import { Skeleton } from '../ui/Feedback';
import { EmptyState } from '../ui/States';
import { ReferenceTypeBadge, TransactionTypeBadge } from './InventoryBadges';

interface InventoryTransactionsTableProps {
  transactions: InventoryTransaction[];
  loading?: boolean;
  showItemColumn?: boolean;
  unitByItemId?: Record<number, UnitOfMeasurement>;
  emptyTitle?: string;
  emptyDescription?: string;
}

function renderReferenceLink(tx: InventoryTransaction) {
  if (tx.referenceId === null || tx.referenceId === undefined) {
    return <span className="text-xs text-ink-muted">—</span>;
  }

  if (tx.referenceType === 'MILLING') {
    return (
      <Link
        to={`/milling/${tx.referenceId}`}
        className="inline-flex items-center gap-1 font-mono text-xs font-semibold text-brand hover:underline"
      >
        Batch #{tx.referenceId}
        <ArrowUpRight className="h-3 w-3" />
      </Link>
    );
  }

  if (tx.referenceType === 'PURCHASE') {
    return (
      <Link
        to={`/procurements/${tx.referenceId}`}
        className="inline-flex items-center gap-1 font-mono text-xs font-semibold text-brand hover:underline"
      >
        Proc #{tx.referenceId}
        <ArrowUpRight className="h-3 w-3" />
      </Link>
    );
  }

  return <span className="font-mono text-xs text-ink-secondary">#{tx.referenceId}</span>;
}

export function InventoryTransactionsTable({
  transactions,
  loading = false,
  showItemColumn = true,
  unitByItemId = {},
  emptyTitle = 'No stock movements recorded',
  emptyDescription = 'Transactions will appear here once stock is added, reduced, adjusted, or posted from milling.',
}: InventoryTransactionsTableProps) {
  if (loading) {
    return (
      <div className="space-y-3 p-5">
        {Array.from({ length: 5 }).map((_, i) => (
          <Skeleton key={i} className="h-12 w-full" />
        ))}
      </div>
    );
  }

  if (transactions.length === 0) {
    return (
      <EmptyState
        icon={History}
        title={emptyTitle}
        description={emptyDescription}
      />
    );
  }

  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[780px] border-collapse text-left text-sm">
        <thead>
          <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            <th className="px-5 py-3">Date & Time</th>
            {showItemColumn && <th className="px-4 py-3">Item</th>}
            <th className="px-4 py-3">Type</th>
            <th className="px-4 py-3 text-right">Quantity</th>
            <th className="px-4 py-3 text-right">Unit Cost</th>
            <th className="px-4 py-3 text-right">Total Cost</th>
            <th className="px-4 py-3">Reference</th>
            <th className="px-5 py-3">Notes / Reason</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-line">
          {transactions.map((tx) => {
            const unit = unitByItemId[tx.inventoryItemId];
            const prefix =
              tx.transactionType === 'STOCK_IN'
                ? '+'
                : tx.transactionType === 'STOCK_OUT'
                  ? '-'
                  : 'Δ ';
            const qtyColor =
              tx.transactionType === 'STOCK_IN'
                ? 'text-success'
                : tx.transactionType === 'STOCK_OUT'
                  ? 'text-danger'
                  : 'text-info';

            return (
              <tr key={tx.id} className="transition-colors hover:bg-surface-subtle/70">
                <td className="px-5 py-3.5 text-xs whitespace-nowrap text-ink-secondary">
                  <div className="font-medium text-ink">{formatDateTime(tx.transactionDate)}</div>
                  <div className="font-mono text-[11px] text-ink-muted">Txn #{tx.id}</div>
                </td>

                {showItemColumn && (
                  <td className="px-4 py-3.5">
                    <Link
                      to={`/inventory/${tx.inventoryItemId}`}
                      className="font-semibold text-ink hover:text-brand"
                    >
                      {tx.itemName}
                    </Link>
                    <div className="font-mono text-[11px] text-ink-muted">{tx.itemCode}</div>
                  </td>
                )}

                <td className="px-4 py-3.5 whitespace-nowrap">
                  <TransactionTypeBadge type={tx.transactionType} />
                </td>

                <td
                  className={`px-4 py-3.5 text-right font-semibold whitespace-nowrap tabular-nums ${qtyColor}`}
                  title={
                    tx.transactionType === 'ADJUSTMENT'
                      ? 'Backend records absolute quantity delta for adjustments'
                      : undefined
                  }
                >
                  {prefix}
                  {formatStockQuantity(tx.quantity, unit)}
                </td>

                <td className="px-4 py-3.5 text-right text-xs whitespace-nowrap tabular-nums text-ink-secondary">
                  {formatCurrency(tx.unitCost)}
                </td>

                <td className="px-4 py-3.5 text-right text-xs font-semibold whitespace-nowrap tabular-nums text-ink">
                  {formatCurrency(tx.totalCost)}
                </td>

                <td className="px-4 py-3.5 whitespace-nowrap">
                  <div className="flex flex-col items-start gap-1">
                    <ReferenceTypeBadge type={tx.referenceType} />
                    {renderReferenceLink(tx)}
                  </div>
                </td>

                <td className="max-w-xs px-5 py-3.5 text-xs leading-relaxed text-ink-secondary">
                  {tx.notes ? (
                    <span className="line-clamp-2" title={tx.notes}>
                      {tx.notes}
                    </span>
                  ) : (
                    <span className="text-ink-muted">—</span>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
