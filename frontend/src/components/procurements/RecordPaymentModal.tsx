import { useEffect, useState, type FormEvent } from 'react';
import { IndianRupee } from 'lucide-react';
import { updateProcurement } from '../../api/procurementApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import { procurementToRequestPayload, type Procurement } from '../../types/procurement';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';
import { PaymentStatusBadge } from './PaymentStatusBadge';

interface RecordPaymentModalProps {
  open: boolean;
  procurement: Procurement | null;
  onClose: () => void;
  onSaved: (updated: Procurement) => void;
}

function roundCurrency(value: number): number {
  return Math.round((value + Number.EPSILON) * 100) / 100;
}

export function RecordPaymentModal({
  open,
  procurement,
  onClose,
  onSaved,
}: RecordPaymentModalProps) {
  const [additionalAmount, setAdditionalAmount] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open) return;
    setAdditionalAmount('');
    setError(null);
    setSubmitting(false);
  }, [open, procurement]);

  if (!procurement) return null;

  const parsedAdd = Number.parseFloat(additionalAmount);
  const hasValidAdd = Number.isFinite(parsedAdd) && parsedAdd > 0;
  const projectedPaid = hasValidAdd
    ? roundCurrency(procurement.paidAmount + parsedAdd)
    : procurement.paidAmount;
  const projectedBalance = roundCurrency(procurement.totalAmount - projectedPaid);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!procurement || submitting) return;

    setError(null);
    const amountRaw = additionalAmount.trim();
    const amount = Number.parseFloat(amountRaw);
    if (!amountRaw || !Number.isFinite(amount) || amount <= 0) {
      setError('Enter a payment amount greater than zero.');
      return;
    }
    if (!/^\d{1,12}(\.\d{1,2})?$/.test(amountRaw)) {
      setError('Payment amount may have up to 12 digits and 2 decimal places.');
      return;
    }
    if (amount > procurement.balanceAmount) {
      setError(
        `Payment amount cannot exceed the outstanding balance (${formatCurrency(procurement.balanceAmount)}).`,
      );
      return;
    }

    const newPaidAmount = roundCurrency(procurement.paidAmount + amount);
    const payload = procurementToRequestPayload(procurement, { paidAmount: newPaidAmount });

    setSubmitting(true);
    try {
      const updated = await updateProcurement(procurement.id, payload);
      onSaved(updated);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  const formId = 'record-procurement-payment-form';

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="sm"
      disableClose={submitting}
      title="Update Farmer Payment"
      subtitle={`${procurement.procurementCode} · ${procurement.farmerName}`}
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button type="submit" form={formId} variant="primary" size="md" isLoading={submitting}>
            Apply Payment
          </Button>
        </>
      }
    >
      <form id={formId} onSubmit={handleSubmit} className="space-y-4" noValidate>
        <Alert variant="info" title="Backend payment update model">
          Payments are updated directly on the procurement record via{' '}
          <code className="font-mono text-[11px]">PUT /api/v1/procurements/{procurement.id}</code>.
          The server validates totals, updates the status, and replaces the journal entry. No
          separate payment history ledger exists in the backend.
        </Alert>

        {error && <Alert variant="error">{error}</Alert>}

        <div className="grid grid-cols-2 gap-3 rounded-xl border border-line bg-surface-subtle p-3.5 text-xs">
          <div>
            <p className="text-ink-muted">Total Amount</p>
            <p className="mt-0.5 tabular-nums text-sm font-bold text-ink">
              {formatCurrency(procurement.totalAmount)}
            </p>
          </div>
          <div>
            <p className="text-ink-muted">Current Status</p>
            <div className="mt-0.5">
              <PaymentStatusBadge status={procurement.paymentStatus} />
            </div>
          </div>
          <div>
            <p className="text-ink-muted">Already Paid</p>
            <p className="mt-0.5 tabular-nums text-sm font-semibold text-success">
              {formatCurrency(procurement.paidAmount)}
            </p>
          </div>
          <div>
            <p className="text-ink-muted">Outstanding Balance</p>
            <p className="mt-0.5 tabular-nums text-sm font-semibold text-danger">
              {formatCurrency(procurement.balanceAmount)}
            </p>
          </div>
        </div>

        <div className="space-y-2">
          <Input
            label="Additional Payment Amount (INR) *"
            type="number"
            inputMode="decimal"
            step="0.01"
            min="0.01"
            max={String(procurement.balanceAmount)}
            placeholder="0.00"
            value={additionalAmount}
            onChange={(e) => {
              setAdditionalAmount(e.target.value);
              if (error) setError(null);
            }}
            leftIcon={<IndianRupee className="h-4 w-4" />}
            disabled={submitting}
            autoFocus
            required
          />
          <button
            type="button"
            onClick={() => {
              setAdditionalAmount(procurement.balanceAmount.toFixed(2));
              if (error) setError(null);
            }}
            disabled={submitting}
            className="cursor-pointer text-xs font-semibold text-brand hover:underline disabled:opacity-50"
          >
            Settle full balance ({formatCurrency(procurement.balanceAmount)})
          </button>
        </div>

        {hasValidAdd && (
          <div className="flex items-center justify-between rounded-lg border border-line bg-white px-3.5 py-2.5 text-xs">
            <span className="text-ink-secondary">
              New paid total:{' '}
              <strong className="tabular-nums text-ink">{formatCurrency(projectedPaid)}</strong>
            </span>
            <span className="text-ink-secondary">
              Remaining:{' '}
              <strong
                className={`tabular-nums ${projectedBalance < 0 ? 'text-danger' : 'text-ink'}`}
              >
                {formatCurrency(projectedBalance)}
              </strong>
            </span>
          </div>
        )}
      </form>
    </Modal>
  );
}
