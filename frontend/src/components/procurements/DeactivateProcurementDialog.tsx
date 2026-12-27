import { useState } from 'react';
import { deactivateProcurement } from '../../api/procurementApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import type { Procurement } from '../../types/procurement';
import { Alert } from '../ui/Alert';
import { ConfirmDialog } from '../ui/ConfirmDialog';

interface DeactivateProcurementDialogProps {
  procurement: Procurement | null;
  onClose: () => void;
  onDeactivated: (updated: Procurement) => void;
}

export function DeactivateProcurementDialog({
  procurement,
  onClose,
  onDeactivated,
}: DeactivateProcurementDialogProps) {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleConfirm() {
    if (!procurement || submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const updated = await deactivateProcurement(procurement.id);
      onDeactivated(updated);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ConfirmDialog
      open={Boolean(procurement)}
      onClose={() => {
        if (!submitting) {
          setError(null);
          onClose();
        }
      }}
      onConfirm={() => void handleConfirm()}
      title="Deactivate Procurement"
      confirmLabel="Deactivate"
      variant="danger"
      isLoading={submitting}
      description={
        procurement ? (
          <div className="space-y-3">
            {error && <Alert variant="error">{error}</Alert>}
            <p>
              Deactivate <strong className="text-ink">{procurement.procurementCode}</strong> from{' '}
              <strong className="text-ink">{procurement.farmerName}</strong> (
              {formatCurrency(procurement.totalAmount)})?
            </p>
            <p className="text-xs text-ink-muted">
              This soft-deletes the procurement record from active lists and reverses its posted
              accounting journal entries. Historical database rows remain preserved.
            </p>
          </div>
        ) : null
      }
    />
  );
}
