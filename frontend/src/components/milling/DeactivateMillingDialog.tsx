import { useState } from 'react';
import { deactivateMillingBatch } from '../../api/millingApi';
import { normalizeApiError } from '../../lib/errors';
import { formatWeight } from '../../lib/format';
import type { MillingBatch } from '../../types/milling';
import { Alert } from '../ui/Alert';
import { ConfirmDialog } from '../ui/ConfirmDialog';

interface DeactivateMillingDialogProps {
  batch: MillingBatch | null;
  onClose: () => void;
  onDeactivated: (updated: MillingBatch) => void;
}

export function DeactivateMillingDialog({
  batch,
  onClose,
  onDeactivated,
}: DeactivateMillingDialogProps) {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleConfirm() {
    if (!batch || submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const updated = await deactivateMillingBatch(batch.id);
      onDeactivated(updated);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ConfirmDialog
      open={Boolean(batch)}
      onClose={() => {
        if (!submitting) {
          setError(null);
          onClose();
        }
      }}
      onConfirm={() => void handleConfirm()}
      title="Deactivate Milling Batch"
      confirmLabel="Deactivate"
      variant="danger"
      isLoading={submitting}
      description={
        batch ? (
          <div className="space-y-3">
            {error && <Alert variant="error">{error}</Alert>}
            <p>
              Deactivate <strong className="text-ink">{batch.batchCode}</strong> ({batch.paddyVariety},{' '}
              {formatWeight(batch.inputPaddyWeight)} input) for{' '}
              <strong className="text-ink">{batch.farmerName}</strong>?
            </p>
            <p className="text-xs text-ink-muted">
              This soft-deletes the milling batch from active lists and frees its input weight on
              the linked procurement lot. It does not automatically reverse previously posted
              inventory transactions.
            </p>
          </div>
        ) : null
      }
    />
  );
}
