import { useEffect, useState, type FormEvent } from 'react';
import { recordSalesPayment } from '../../api/salesApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import type { SalesOrder } from '../../types/sales';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

interface RecordSalesPaymentModalProps {
  open: boolean;
  order: SalesOrder | null;
  onClose: () => void;
  onRecorded: (updated: SalesOrder, amount: number) => void;
}

export function RecordSalesPaymentModal({
  open,
  order,
  onClose,
  onRecorded,
}: RecordSalesPaymentModalProps) {
  const [amount, setAmount] = useState('');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [confirmStep, setConfirmStep] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open || !order) return;
    setAmount('');
    setNotes('');
    setError(null);
    setConfirmStep(false);
    setSubmitting(false);
  }, [open, order]);

  if (!order) return null;

  const outstanding = Number(order.outstandingAmount ?? 0);
  const parsedAmount = Number.parseFloat(amount.trim());
  const hasValidAmount =
    Number.isFinite(parsedAmount) && parsedAmount > 0.01 && parsedAmount <= outstanding;
  const remainingAfter = hasValidAmount ? Math.max(0, outstanding - parsedAmount) : outstanding;
  const isDraftPrepayment = order.orderStatus === 'DRAFT';

  function validate(): boolean {
    if (!amount.trim() || !Number.isFinite(parsedAmount)) {
      setError('Enter a valid payment amount.');
      return false;
    }
    // Backend @DecimalMin(value = "0.01", inclusive = false)
    if (parsedAmount <= 0.01) {
      setError('Payment amount must be greater than ₹0.01.');
      return false;
    }
    if (parsedAmount > outstanding) {
      setError(`Payment cannot exceed outstanding balance (${formatCurrency(outstanding)}).`);
      return false;
    }
    if (notes.trim().length > 200) {
      setError('Payment notes must not exceed 200 characters.');
      return false;
    }
    return true;
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (submitting) return;
    setError(null);
    if (!validate()) {
      setConfirmStep(false);
      return;
    }
    if (!confirmStep) {
      setConfirmStep(true);
      return;
    }
    void executePayment();
  }

  async function executePayment() {
    if (!order || submitting) return;
    setSubmitting(true);
    setError(null);
    const rounded = Math.round((parsedAmount + Number.EPSILON) * 100) / 100;
    try {
      const updated = await recordSalesPayment(order.id, {
        amount: rounded,
        ...(notes.trim() ? { notes: notes.trim() } : {}),
      });
      onRecorded(updated, rounded);
    } catch (err) {
      setError(normalizeApiError(err).message);
      setConfirmStep(false);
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
      title={`Record Payment — ${order.orderNumber}`}
      subtitle={`${order.customerName} · Outstanding: ${formatCurrency(outstanding)}`}
      footer={
        confirmStep ? (
          <>
            <Button
              variant="outline"
              size="md"
              onClick={() => setConfirmStep(false)}
              disabled={submitting}
            >
              Back
            </Button>
            <Button
              variant="primary"
              size="md"
              onClick={() => void executePayment()}
              isLoading={submitting}
            >
              Confirm Payment ({formatCurrency(parsedAmount)})
            </Button>
          </>
        ) : (
          <>
            <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
              Cancel
            </Button>
            <Button type="submit" form="sales-payment-form" variant="primary" size="md">
              Review Payment
            </Button>
          </>
        )
      }
    >
      <div className="space-y-4">
        {isDraftPrepayment && (
          <Alert variant="info" title="Draft prepayment">
            Recording payment on a DRAFT order books it as a customer advance (liability) in
            accounting and does not reduce the customer’s receivable until the order is confirmed.
          </Alert>
        )}

        <Alert variant="info">
          Backend <code className="font-mono text-[11px]">SalesPaymentRequestDTO</code> currently
          captures <strong>amount</strong> and optional <strong>notes</strong> only (payment
          method, date, and reference number fields are not yet supported; server timestamps the
          payment).
        </Alert>

        {error && <Alert variant="error">{error}</Alert>}

        <div className="grid grid-cols-3 gap-3 rounded-xl border border-line bg-surface-subtle p-3.5 text-center text-xs">
          <div>
            <p className="text-ink-muted">Order Total</p>
            <p className="mt-0.5 tabular-nums font-bold text-ink">
              {formatCurrency(order.totalAmount)}
            </p>
          </div>
          <div>
            <p className="text-ink-muted">Paid So Far</p>
            <p className="mt-0.5 tabular-nums font-bold text-success">
              {formatCurrency(order.paidAmount)}
            </p>
          </div>
          <div>
            <p className="text-ink-muted">Remaining After</p>
            <p className="mt-0.5 tabular-nums font-bold text-danger">
              {formatCurrency(remainingAfter)}
            </p>
          </div>
        </div>

        {confirmStep ? (
          <Alert variant="warning" title="Confirm payment submission">
            <p className="text-xs">
              Record <strong>{formatCurrency(parsedAmount)}</strong> against order{' '}
              <strong className="font-mono">{order.orderNumber}</strong>? This posts a balanced
              journal entry (<code className="font-mono">JE-PAY-{order.orderNumber}-*</code>) and
              cannot be undone individually without cancelling the order.
            </p>
            {notes.trim() && (
              <p className="mt-1 text-xs">
                <strong>Notes:</strong> {notes.trim()}
              </p>
            )}
          </Alert>
        ) : (
          <form id="sales-payment-form" onSubmit={handleSubmit} className="space-y-4">
            <div className="space-y-1.5">
              <div className="flex items-end gap-2">
                <div className="flex-1">
                  <Input
                    label="Payment Amount (INR) *"
                    type="number"
                    step="0.01"
                    min="0.02"
                    max={outstanding}
                    placeholder="0.00"
                    value={amount}
                    onChange={(e) => {
                      setAmount(e.target.value);
                      setError(null);
                    }}
                    autoFocus
                  />
                </div>
                <Button
                  variant="outline"
                  size="md"
                  onClick={() => {
                    setAmount(outstanding.toFixed(2));
                    setError(null);
                  }}
                >
                  Pay Full
                </Button>
              </div>
              <p className="text-[11px] text-ink-muted">
                Must be greater than ₹0.01 and at most {formatCurrency(outstanding)}.
              </p>
            </div>

            <div className="space-y-1.5">
              <label
                htmlFor="sales-pay-notes"
                className="block text-xs font-semibold tracking-wide text-ink-secondary"
              >
                Notes / Reference (optional)
              </label>
              <textarea
                id="sales-pay-notes"
                rows={2}
                maxLength={200}
                placeholder="e.g. UPI Ref #123456 or NEFT receipt"
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                className="block w-full rounded-lg border border-line-strong bg-white px-3.5 py-2 text-sm text-ink placeholder:text-ink-muted/75 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
              />
              <p className="text-right text-[11px] tabular-nums text-ink-muted">{notes.length}/200</p>
            </div>
          </form>
        )}
      </div>
    </Modal>
  );
}
