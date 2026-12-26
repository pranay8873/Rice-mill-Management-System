import { useState } from 'react';
import { deactivateFarmer } from '../../api/farmerApi';
import { useToast } from '../../context/ToastContext';
import { normalizeApiError } from '../../lib/errors';
import type { Farmer } from '../../types/farmer';
import { ConfirmDialog } from '../ui/ConfirmDialog';

interface DeactivateFarmerDialogProps {
  farmer: Farmer | null;
  onClose: () => void;
  onDeactivated: (farmer: Farmer) => void;
}

export function DeactivateFarmerDialog({
  farmer,
  onClose,
  onDeactivated,
}: DeactivateFarmerDialogProps) {
  const { showToast } = useToast();
  const [submitting, setSubmitting] = useState(false);

  async function handleConfirm() {
    if (!farmer || submitting) return;
    setSubmitting(true);
    try {
      const updated = await deactivateFarmer(farmer.id);
      showToast({
        title: 'Farmer deactivated',
        description: `${updated.fullName} (${updated.farmerCode}) has been marked inactive. Historical records remain intact.`,
        variant: 'success',
      });
      onDeactivated(updated);
    } catch (error) {
      showToast({
        title: 'Deactivation failed',
        description: normalizeApiError(error).message,
        variant: 'error',
      });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ConfirmDialog
      open={Boolean(farmer)}
      onClose={onClose}
      onConfirm={() => void handleConfirm()}
      variant="danger"
      isLoading={submitting}
      confirmLabel={submitting ? 'Deactivating…' : 'Deactivate Farmer'}
      title="Deactivate farmer account?"
      description={
        farmer && (
          <div className="space-y-2.5">
            <p>
              You are about to deactivate{' '}
              <span className="font-semibold text-ink">{farmer.fullName}</span>{' '}
              (<span className="font-mono text-xs text-ink">{farmer.farmerCode}</span>).
            </p>
            <p className="rounded-lg border border-line bg-surface-subtle px-3 py-2 text-xs text-ink-secondary">
              Deactivation is a <strong className="text-ink">soft delete</strong>. This farmer will
              never be permanently removed, and all historical procurement and milling records are
              preserved.
            </p>
          </div>
        )
      }
    />
  );
}
