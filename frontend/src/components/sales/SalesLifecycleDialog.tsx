import { useState } from 'react';
import {
  cancelSalesOrder,
  completeSalesOrder,
  confirmSalesOrder,
} from '../../api/salesApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import type { SalesOrder } from '../../types/sales';
import { Alert } from '../ui/Alert';
import { ConfirmDialog } from '../ui/ConfirmDialog';

export type SalesLifecycleAction = 'confirm' | 'complete' | 'cancel';

interface SalesLifecycleDialogProps {
  order: SalesOrder | null;
  action: SalesLifecycleAction | null;
  onClose: () => void;
  onCompleted: (order: SalesOrder, action: SalesLifecycleAction) => void;
}

export function SalesLifecycleDialog({
  order,
  action,
  onClose,
  onCompleted,
}: SalesLifecycleDialogProps) {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!order || !action) return null;

  const meta = {
    confirm: {
      title: 'Confirm Sales Order',
      confirmLabel: 'Confirm Order & Deduct Stock',
      variant: 'warning' as const,
    },
    complete: {
      title: 'Complete Sales Order',
      confirmLabel: 'Mark as Completed',
      variant: 'warning' as const,
    },
    cancel: {
      title: 'Cancel Sales Order',
      confirmLabel: 'Cancel Order',
      variant: 'danger' as const,
    },
  }[action];

  async function handleConfirm() {
    if (!order || !action || submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const updated =
        action === 'confirm'
          ? await confirmSalesOrder(order.id)
          : action === 'complete'
            ? await completeSalesOrder(order.id)
            : await cancelSalesOrder(order.id);
      onCompleted(updated, action);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ConfirmDialog
      open={Boolean(order && action)}
      onClose={() => {
        if (!submitting) {
          setError(null);
          onClose();
        }
      }}
      onConfirm={() => void handleConfirm()}
      title={meta.title}
      confirmLabel={meta.confirmLabel}
      variant={meta.variant}
      isLoading={submitting}
      description={
        <div className="space-y-3">
          {error && <Alert variant="error">{error}</Alert>}
          <p>
            Order <strong className="font-mono text-ink">{order.orderNumber}</strong> for{' '}
            <strong className="text-ink">{order.customerName}</strong> (
            <strong className="tabular-nums text-ink">{formatCurrency(order.totalAmount)}</strong>).
          </p>

          {action === 'confirm' && (
            <Alert variant="info" title="What confirmation performs atomically">
              <ul className="list-disc space-y-1 pl-4 text-xs">
                <li>Checks customer credit limit and verifies all items are MILL_OWNED.</li>
                <li>Deducts stock for {order.items?.length ?? 0} line item(s) and records STOCK_OUT (SALE).</li>
                <li>Adds unpaid balance ({formatCurrency(order.outstandingAmount)}) to customer receivable.</li>
                <li>Posts balanced accounting journal entry <code className="font-mono">JE-SO-{order.orderNumber}</code>.</li>
              </ul>
            </Alert>
          )}

          {action === 'complete' && (
            <p className="text-xs text-ink-muted">
              Marks this order as <strong>COMPLETED</strong> without deducting stock again.
              {Number(order.outstandingAmount ?? 0) > 0 && (
                <>
                  {' '}
                  Note: remaining balance is{' '}
                  <strong className="text-danger">{formatCurrency(order.outstandingAmount)}</strong>.
                </>
              )}
            </p>
          )}

          {action === 'cancel' && (
            <Alert variant={order.stockDeducted ? 'warning' : 'info'}>
              {order.stockDeducted ? (
                <span>
                  This order was confirmed. Cancelling will <strong>restore deducted stock</strong>,
                  reduce customer outstanding balance by{' '}
                  <strong>{formatCurrency(order.outstandingAmount)}</strong>, and{' '}
                  <strong>reverse linked accounting journal entries</strong>.
                </span>
              ) : (
                <span>
                  This draft order has not deducted stock or created a receivable. Cancelling will
                  only mark it <strong>CANCELLED</strong>.
                </span>
              )}
            </Alert>
          )}
        </div>
      }
    />
  );
}
