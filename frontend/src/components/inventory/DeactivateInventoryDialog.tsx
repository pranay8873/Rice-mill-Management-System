import { useState } from 'react';
import { deactivateInventoryItem } from '../../api/inventoryApi';
import { normalizeApiError } from '../../lib/errors';
import { formatStockQuantity, type InventoryItem } from '../../types/inventory';
import { Alert } from '../ui/Alert';
import { ConfirmDialog } from '../ui/ConfirmDialog';

interface DeactivateInventoryDialogProps {
  item: InventoryItem | null;
  onClose: () => void;
  onDeactivated: (item: InventoryItem) => void;
}

export function DeactivateInventoryDialog({
  item,
  onClose,
  onDeactivated,
}: DeactivateInventoryDialogProps) {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!item) return null;

  async function handleConfirm() {
    if (!item || submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const updated = await deactivateInventoryItem(item.id);
      onDeactivated(updated);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ConfirmDialog
      open={Boolean(item)}
      onClose={() => {
        if (!submitting) {
          setError(null);
          onClose();
        }
      }}
      onConfirm={() => void handleConfirm()}
      title="Deactivate Inventory Item"
      confirmLabel="Deactivate Item"
      variant="danger"
      isLoading={submitting}
      description={
        <div className="space-y-3">
          {error && <Alert variant="error">{error}</Alert>}
          <p>
            Are you sure you want to deactivate{' '}
            <strong className="text-ink">{item.itemName}</strong>{' '}
            <span className="font-mono text-xs text-ink-muted">({item.itemCode})</span>?
          </p>
          <p className="text-xs text-ink-muted">
            Current stock:{' '}
            <strong className="tabular-nums text-ink">
              {formatStockQuantity(item.currentStock, item.unitOfMeasurement)}
            </strong>
            . Movement history is preserved, but deactivated items cannot receive new stock
            movements or milling postings. Note: there is currently no reactivation endpoint on the
            backend.
          </p>
        </div>
      }
    />
  );
}
