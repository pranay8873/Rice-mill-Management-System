import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Calendar, IndianRupee, Scale, Truck, Wheat } from 'lucide-react';
import { createProcurement, updateProcurement } from '../../api/procurementApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency, formatWeight } from '../../lib/format';
import type { Farmer } from '../../types/farmer';
import {
  COMMON_PADDY_VARIETIES,
  calculateProcurementPreview,
  createEmptyProcurementForm,
  normalizeProcurementPayload,
  procurementToFormValues,
  validateProcurementForm,
  type Procurement,
  type ProcurementFormErrors,
  type ProcurementFormValues,
} from '../../types/procurement';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';
import { PaymentStatusBadge } from './PaymentStatusBadge';

interface ProcurementFormModalProps {
  open: boolean;
  mode: 'create' | 'edit';
  activeFarmers: Farmer[];
  initialProcurement?: Procurement | null;
  defaultFarmerId?: number | null;
  onClose: () => void;
  onSaved: (procurement: Procurement, mode: 'create' | 'edit') => void;
}

export function ProcurementFormModal({
  open,
  mode,
  activeFarmers,
  initialProcurement,
  defaultFarmerId,
  onClose,
  onSaved,
}: ProcurementFormModalProps) {
  const [values, setValues] = useState<ProcurementFormValues>(createEmptyProcurementForm);
  const [fieldErrors, setFieldErrors] = useState<ProcurementFormErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open) return;
    if (mode === 'edit' && initialProcurement) {
      setValues(procurementToFormValues(initialProcurement));
    } else {
      const empty = createEmptyProcurementForm();
      if (defaultFarmerId) {
        empty.farmerId = String(defaultFarmerId);
      }
      setValues(empty);
    }
    setFieldErrors({});
    setFormError(null);
    setSubmitting(false);
  }, [open, mode, initialProcurement, defaultFarmerId]);

  const preview = useMemo(() => calculateProcurementPreview(values), [values]);

  const initialFarmerMissingFromActive = useMemo(() => {
    if (mode !== 'edit' || !initialProcurement) return false;
    return !activeFarmers.some((f) => f.id === initialProcurement.farmerId);
  }, [mode, initialProcurement, activeFarmers]);

  function handleChange(field: keyof ProcurementFormValues, value: string) {
    setValues((prev) => ({ ...prev, [field]: value }));
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: undefined }));
    }
    if (formError) {
      setFormError(null);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) return;

    setFormError(null);
    const errors = validateProcurementForm(values);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    const payload = normalizeProcurementPayload(values);
    setSubmitting(true);

    try {
      const saved =
        mode === 'edit' && initialProcurement
          ? await updateProcurement(initialProcurement.id, payload)
          : await createProcurement(payload);
      onSaved(saved, mode);
    } catch (error) {
      const normalized = normalizeApiError(error);
      if (normalized.fieldErrors) {
        setFieldErrors((prev) => ({
          ...prev,
          ...(normalized.fieldErrors as ProcurementFormErrors),
        }));
      }
      setFormError(normalized.message);
    } finally {
      setSubmitting(false);
    }
  }

  const formId = 'procurement-form';

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="lg"
      disableClose={submitting}
      title={mode === 'edit' ? 'Edit Procurement' : 'Record Paddy Procurement'}
      subtitle={
        mode === 'edit' && initialProcurement
          ? `Updating ${initialProcurement.procurementCode}. Saving recalculates totals and replaces the accounting journal entry.`
          : 'Weights are recorded in kilograms (kg). Net weight, total amount, balance, and status are computed by the server.'
      }
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button type="submit" form={formId} variant="primary" size="md" isLoading={submitting}>
            {mode === 'edit' ? 'Save Changes' : 'Record Procurement'}
          </Button>
        </>
      }
    >
      <form id={formId} onSubmit={handleSubmit} className="space-y-5" noValidate>
        {formError && <Alert variant="error" title="Could not save procurement">{formError}</Alert>}

        {initialFarmerMissingFromActive && initialProcurement && (
          <Alert variant="warning" title="Linked farmer is currently inactive">
            {initialProcurement.farmerName} is inactive. The backend requires an active farmer to
            update a procurement—reactivate the farmer first or select a different active farmer.
          </Alert>
        )}

        <div className="grid gap-4 sm:grid-cols-2">
          <div className="space-y-1.5 sm:col-span-2">
            <label
              htmlFor="procurement-farmer"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Farmer <span className="text-danger">*</span>
            </label>
            <select
              id="procurement-farmer"
              value={values.farmerId}
              onChange={(e) => handleChange('farmerId', e.target.value)}
              disabled={submitting}
              className={[
                'block h-10.5 w-full rounded-lg border bg-white px-3.5 text-sm text-ink',
                'transition-all duration-150 focus:outline-none focus:ring-2',
                fieldErrors.farmerId
                  ? 'border-red-300 focus:border-red-500 focus:ring-red-200'
                  : 'border-line-strong hover:border-[#b7bfb5] focus:border-brand focus:ring-brand/15',
                'disabled:cursor-not-allowed disabled:bg-canvas disabled:text-ink-muted',
              ].join(' ')}
            >
              <option value="">Select an active farmer…</option>
              {initialFarmerMissingFromActive && initialProcurement && (
                <option value={String(initialProcurement.farmerId)}>
                  {initialProcurement.farmerName} (Inactive)
                </option>
              )}
              {activeFarmers.map((farmer) => (
                <option key={farmer.id} value={String(farmer.id)}>
                  {farmer.fullName} — {farmer.farmerCode}
                  {farmer.phoneNumber ? ` (${farmer.phoneNumber})` : ''}
                </option>
              ))}
            </select>
            {fieldErrors.farmerId ? (
              <p className="text-xs font-medium text-danger">{fieldErrors.farmerId}</p>
            ) : activeFarmers.length === 0 ? (
              <p className="text-xs text-warning">
                No active farmers found. Register or reactivate a farmer first.
              </p>
            ) : null}
          </div>

          <Input
            label="Procurement Date *"
            type="date"
            value={values.procurementDate}
            onChange={(e) => handleChange('procurementDate', e.target.value)}
            error={fieldErrors.procurementDate}
            leftIcon={<Calendar className="h-4 w-4" />}
            disabled={submitting}
            required
          />

          <div className="space-y-1.5">
            <Input
              label="Paddy Variety *"
              type="text"
              placeholder="e.g. BPT-5204, Sona Masoori"
              list="paddy-varieties-list"
              maxLength={100}
              value={values.paddyVariety}
              onChange={(e) => handleChange('paddyVariety', e.target.value)}
              error={fieldErrors.paddyVariety}
              leftIcon={<Wheat className="h-4 w-4" />}
              disabled={submitting}
              required
            />
            <datalist id="paddy-varieties-list">
              {COMMON_PADDY_VARIETIES.map((variety) => (
                <option key={variety} value={variety} />
              ))}
            </datalist>
          </div>
        </div>

        <div className="rounded-xl border border-line bg-surface-subtle p-4 space-y-4">
          <div className="flex items-center gap-2 text-xs font-semibold tracking-wider text-ink-secondary uppercase">
            <Scale className="h-3.5 w-3.5 text-brand" />
            <span>Weight & Pricing (kg / INR)</span>
          </div>

          <div className="grid gap-4 sm:grid-cols-3">
            <Input
              label="Gross Weight (kg) *"
              type="number"
              inputMode="decimal"
              step="0.001"
              min="0.001"
              placeholder="0.000"
              value={values.grossWeight}
              onChange={(e) => handleChange('grossWeight', e.target.value)}
              error={fieldErrors.grossWeight}
              disabled={submitting}
              required
            />
            <Input
              label="Tare Weight (kg) *"
              type="number"
              inputMode="decimal"
              step="0.001"
              min="0"
              placeholder="0.000"
              value={values.tareWeight}
              onChange={(e) => handleChange('tareWeight', e.target.value)}
              error={fieldErrors.tareWeight}
              disabled={submitting}
              required
            />
            <Input
              label="Price per kg (INR) *"
              type="number"
              inputMode="decimal"
              step="0.01"
              min="0.01"
              placeholder="0.00"
              value={values.pricePerKg}
              onChange={(e) => handleChange('pricePerKg', e.target.value)}
              error={fieldErrors.pricePerKg}
              leftIcon={<IndianRupee className="h-4 w-4" />}
              disabled={submitting}
              required
            />
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <Input
              label="Paid Amount (INR)"
              type="number"
              inputMode="decimal"
              step="0.01"
              min="0"
              placeholder="0.00"
              hint="Optional; leave 0 if unpaid."
              value={values.paidAmount}
              onChange={(e) => handleChange('paidAmount', e.target.value)}
              error={fieldErrors.paidAmount}
              leftIcon={<IndianRupee className="h-4 w-4" />}
              disabled={submitting}
            />
            <Input
              label="Vehicle Number"
              type="text"
              placeholder="e.g. TS05AB1234"
              maxLength={20}
              value={values.vehicleNumber}
              onChange={(e) => handleChange('vehicleNumber', e.target.value.toUpperCase())}
              error={fieldErrors.vehicleNumber}
              leftIcon={<Truck className="h-4 w-4" />}
              disabled={submitting}
            />
          </div>

          {/* Live formula preview */}
          <div className="grid grid-cols-2 gap-3 rounded-lg border border-line bg-white p-3 sm:grid-cols-4">
            <div>
              <p className="text-[11px] font-medium text-ink-muted">Net Weight (preview)</p>
              <p className="mt-0.5 tabular-nums text-sm font-bold text-ink">
                {formatWeight(preview.netWeight)}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-medium text-ink-muted">Total Amount (preview)</p>
              <p className="mt-0.5 tabular-nums text-sm font-bold text-ink">
                {formatCurrency(preview.totalAmount)}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-medium text-ink-muted">Balance Due (preview)</p>
              <p className="mt-0.5 tabular-nums text-sm font-bold text-ink">
                {formatCurrency(preview.balanceAmount)}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-medium text-ink-muted">Status (preview)</p>
              <div className="mt-0.5">
                <PaymentStatusBadge status={preview.paymentStatus} />
              </div>
            </div>
          </div>
          <p className="text-[11px] text-ink-muted">
            Weights are stored directly in kilograms (no separate bag/loose-quantity columns in the
            backend API). Final totals are calculated and returned by the server.
          </p>
        </div>

        <div className="space-y-1.5">
          <label
            htmlFor="procurement-notes"
            className="block text-xs font-semibold tracking-wide text-ink-secondary"
          >
            Notes
          </label>
          <textarea
            id="procurement-notes"
            rows={2}
            maxLength={500}
            placeholder="Optional moisture reading, lot reference, or delivery remarks…"
            value={values.notes}
            onChange={(e) => handleChange('notes', e.target.value)}
            disabled={submitting}
            className={[
              'block w-full rounded-lg border bg-white px-3.5 py-2.5 text-sm text-ink placeholder:text-ink-muted/75',
              'transition-all duration-150 focus:outline-none focus:ring-2',
              fieldErrors.notes
                ? 'border-red-300 focus:border-red-500 focus:ring-red-200'
                : 'border-line-strong hover:border-[#b7bfb5] focus:border-brand focus:ring-brand/15',
              'disabled:cursor-not-allowed disabled:bg-canvas disabled:text-ink-muted',
            ].join(' ')}
          />
          {fieldErrors.notes ? (
            <p className="text-xs font-medium text-danger">{fieldErrors.notes}</p>
          ) : (
            <p className="text-right text-[11px] text-ink-muted">{values.notes.length}/500</p>
          )}
        </div>
      </form>
    </Modal>
  );
}
