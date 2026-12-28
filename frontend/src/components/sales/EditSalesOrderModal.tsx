import { useEffect, useState, type FormEvent } from 'react';
import { updateSalesOrder } from '../../api/salesApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import {
  getItemDiscountsSum,
  getOrderLevelDiscount,
  todayIsoDate,
  validateExpectedDeliveryDate,
  type SalesOrder,
} from '../../types/sales';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

interface EditSalesOrderModalProps {
  open: boolean;
  order: SalesOrder | null;
  onClose: () => void;
  onUpdated: (order: SalesOrder) => void;
}

export function EditSalesOrderModal({
  open,
  order,
  onClose,
  onUpdated,
}: EditSalesOrderModalProps) {
  const [deliveryDate, setDeliveryDate] = useState('');
  const [deliveryDateError, setDeliveryDateError] = useState<string | null>(null);
  const [orderDiscount, setOrderDiscount] = useState('0');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const minDeliveryDate = todayIsoDate();

  useEffect(() => {
    if (!open || !order) return;
    setDeliveryDate(order.deliveryDate ?? '');
    setDeliveryDateError(null);
    setOrderDiscount(String(getOrderLevelDiscount(order)));
    setNotes(order.notes ?? '');
    setError(null);
    setSubmitting(false);
  }, [open, order]);

  if (!order) return null;

  const originalDeliveryDate = order.deliveryDate ?? '';
  const hasSavedPastDeliveryDate = Boolean(
    originalDeliveryDate && originalDeliveryDate < minDeliveryDate,
  );
  const deliveryDateUnchanged = deliveryDate.trim() === originalDeliveryDate.trim();

  const itemDiscounts = getItemDiscountsSum(order);
  const parsedOrderDiscount = Number.parseFloat(orderDiscount.trim() || '0');
  const safeOrderDiscount =
    Number.isFinite(parsedOrderDiscount) && parsedOrderDiscount >= 0 ? parsedOrderDiscount : 0;
  const previewTotal = Math.max(
    0,
    Number(order.subtotal ?? 0) - (itemDiscounts + safeOrderDiscount) + Number(order.taxAmount ?? 0),
  );

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (!order || submitting) return;

    setError(null);
    const dateErr = validateExpectedDeliveryDate(deliveryDate, {
      originalDate: originalDeliveryDate || null,
      today: minDeliveryDate,
    });
    if (dateErr) {
      setDeliveryDateError(dateErr);
      setError(dateErr);
      return;
    }
    setDeliveryDateError(null);

    if (orderDiscount.trim() !== '') {
      const val = Number.parseFloat(orderDiscount.trim());
      if (!Number.isFinite(val) || val < 0) {
        setError('Order-level discount must be zero or greater.');
        return;
      }
    }
    if (notes.trim().length > 500) {
      setError('Notes must not exceed 500 characters.');
      return;
    }

    setSubmitting(true);
    try {
      const payload: { deliveryDate?: string; discountAmount?: number; notes?: string } = {
        notes: notes.trim(),
        discountAmount: safeOrderDiscount,
      };
      // Only send deliveryDate when present and changed (so an existing past date is preserved untouched)
      if (deliveryDate.trim() && !deliveryDateUnchanged) {
        payload.deliveryDate = deliveryDate.trim();
      }
      const updated = await updateSalesOrder(order.id, payload);
      onUpdated(updated);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="md"
      disableClose={submitting}
      title={`Edit Draft Order — ${order.orderNumber}`}
      subtitle="Backend PUT /api/v1/sales/orders/{id} allows editing delivery date, order-level discount, and notes on DRAFT orders only. Line items cannot be changed after creation."
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="edit-sales-order-form"
            variant="primary"
            size="md"
            isLoading={submitting}
          >
            Save Changes
          </Button>
        </>
      }
    >
      <form id="edit-sales-order-form" onSubmit={(e) => void handleSubmit(e)} className="space-y-4">
        {error && <Alert variant="error">{error}</Alert>}

        {hasSavedPastDeliveryDate && deliveryDateUnchanged && (
          <Alert variant="warning" title="Existing delivery date is in the past">
            This draft currently has saved expected delivery date{' '}
            <strong className="font-mono">{originalDeliveryDate}</strong>. It will be preserved
            unchanged unless you pick a new date on or after{' '}
            <strong className="font-mono">{minDeliveryDate}</strong>.
          </Alert>
        )}

        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Delivery Date"
            type="date"
            min={minDeliveryDate}
            value={deliveryDate}
            error={deliveryDateError ?? undefined}
            hint={
              hasSavedPastDeliveryDate && deliveryDateUnchanged
                ? `Saved date ${originalDeliveryDate} kept unless changed.`
                : `Must be ${minDeliveryDate} or later.`
            }
            onChange={(e) => {
              const next = e.target.value;
              setDeliveryDate(next);
              setDeliveryDateError(
                validateExpectedDeliveryDate(next, {
                  originalDate: originalDeliveryDate || null,
                  today: minDeliveryDate,
                }),
              );
              setError(null);
            }}
          />
          <Input
            label="Order-Level Discount (INR)"
            type="number"
            step="0.01"
            min="0"
            value={orderDiscount}
            onChange={(e) => setOrderDiscount(e.target.value)}
            hint={`Item discounts: ${formatCurrency(itemDiscounts)} (preserved)`}
          />
        </div>

        <div className="space-y-1.5">
          <label
            htmlFor="edit-so-notes"
            className="block text-xs font-semibold tracking-wide text-ink-secondary"
          >
            Notes
          </label>
          <textarea
            id="edit-so-notes"
            rows={3}
            maxLength={500}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="block w-full rounded-lg border border-line-strong bg-white px-3.5 py-2.5 text-sm text-ink placeholder:text-ink-muted/75 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
          />
          <p className="text-right text-[11px] tabular-nums text-ink-muted">{notes.length}/500</p>
        </div>

        <div className="space-y-1.5 rounded-xl border border-line bg-surface-subtle p-4 text-xs">
          <div className="flex justify-between">
            <span className="text-ink-muted">Subtotal</span>
            <span className="tabular-nums font-medium text-ink">{formatCurrency(order.subtotal)}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-ink-muted">Total Discount (Item + Order)</span>
            <span className="tabular-nums font-medium text-danger">
              -{formatCurrency(itemDiscounts + safeOrderDiscount)}
            </span>
          </div>
          <div className="flex justify-between">
            <span className="text-ink-muted">Tax</span>
            <span className="tabular-nums font-medium text-ink">{formatCurrency(order.taxAmount)}</span>
          </div>
          <div className="flex justify-between border-t border-line pt-2 text-sm font-bold text-ink">
            <span>Projected Total</span>
            <span className="tabular-nums">{formatCurrency(previewTotal)}</span>
          </div>
        </div>
      </form>
    </Modal>
  );
}
