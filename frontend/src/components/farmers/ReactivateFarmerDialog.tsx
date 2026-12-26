import { useState } from 'react';
import { activateFarmer } from '../../api/farmerApi';
import { useToast } from '../../context/ToastContext';
import { normalizeApiError } from '../../lib/errors';
import type { Farmer } from '../../types/farmer';
import { ConfirmDialog } from '../ui/ConfirmDialog';

interface ReactivateFarmerDialogProps {
  farmer: Farmer | null;
  onClose: () => void;
  onReactivated: (farmer: Farmer) => void;
}

export function ReactivateFarmerDialog({
  farmer,
  onClose,
  onReactivated,
}: ReactivateFarmerDialogProps) {
  const { showToast } = useToast();
  const [submitting, setSubmitting] = useState(false);

  async function handleConfirm() {
    if (!farmer || submitting) return;
    setSubmitting(true);
    try {
      const updated = await activateFarmer(farmer.id);
      showToast({
        title: 'Farmer reactivated',
        description: `${updated.fullName} (${updated.farmerCode}) is now active again.`,
        variant: 'success',
      });
      onReactivated(updated);
    } catch (error) {
      showToast({
        title: 'Reactivation failed',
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
      variant="warning"
      isLoading={submitting}
      confirmLabel={submitting ? 'Reactivating…' : 'Reactivate Farmer'}
      title="Reactivate farmer account?"
      description={
        farmer && (
          <div className="space-y-2.5">
            <p>
              You are about to reactivate{' '}
              <span className="font-semibold text-ink">{farmer.fullName}</span>{' '}
              (<span className="font-mono text-xs text-ink">{farmer.farmerCode}</span>).
            </p>
            <p className="rounded-lg border border-[#cde0d8] bg-brand-soft/60 px-3 py-2 text-xs text-brand-dark">
              This farmer will become <strong className="font-semibold">active again</strong> for
              new procurements, milling batches, and farmer portal login. All existing historical
              records remain preserved.
            </p>
          </div>
        )
      }
    />
  );
}
