import { useState } from 'react';
import { deactivateCustomer } from '../../api/customerApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import type { Customer } from '../../types/customer';
import { Alert } from '../ui/Alert';
import { ConfirmDialog } from '../ui/ConfirmDialog';

interface DeactivateCustomerDialogProps {
  customer: Customer | null;
  onClose: () => void;
  onDeactivated: (customer: Customer) => void;
}

export function DeactivateCustomerDialog({
  customer,
  onClose,
  onDeactivated,
}: DeactivateCustomerDialogProps) {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!customer) return null;

  const hasOutstanding = Number(customer.outstandingBalance ?? 0) > 0;

  async function handleConfirm() {
    if (!customer || submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const updated = await deactivateCustomer(customer.id);
      onDeactivated(updated);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ConfirmDialog
      open={Boolean(customer)}
      onClose={() => {
        if (!submitting) {
          setError(null);
          onClose();
        }
      }}
      onConfirm={() => void handleConfirm()}
      title="Deactivate Customer"
      confirmLabel="Deactivate Customer"
      variant="danger"
      isLoading={submitting}
      description={
        <div className="space-y-3">
          {error && <Alert variant="error">{error}</Alert>}
          <p>
            Are you sure you want to deactivate{' '}
            <strong className="text-ink">{customer.customerName}</strong>{' '}
            <span className="font-mono text-xs text-ink-muted">({customer.customerCode})</span>?
          </p>
          {hasOutstanding && (
            <Alert variant="warning">
              This customer currently has an outstanding balance of{' '}
              <strong>{formatCurrency(customer.outstandingBalance)}</strong>. Historical orders and
              balances are preserved.
            </Alert>
          )}
          <p className="text-xs text-ink-muted">
            Deactivated customers are removed from the default active directory and cannot receive
            new orders. Note: there is currently no reactivation endpoint on the backend.
          </p>
        </div>
      }
    />
  );
}
