import { useEffect, useMemo, useState, type FormEvent } from 'react';
import axios from 'axios';
import { Calendar, IndianRupee, Scale, Wheat } from 'lucide-react';
import {
  createMillingBatch,
  getMillingBatchesByProcurement,
  updateMillingBatch,
} from '../../api/millingApi';
import { getProcurementsByFarmer } from '../../api/procurementApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency, formatPercent, formatWeight } from '../../lib/format';
import type { Farmer } from '../../types/farmer';
import { COMMON_PADDY_VARIETIES, type Procurement } from '../../types/procurement';
import {
  calculateMillingPreview,
  createEmptyMillingForm,
  millingBatchToFormValues,
  normalizeMillingPayload,
  validateMillingForm,
  type MillingBatch,
  type MillingBatchFormErrors,
  type MillingBatchFormValues,
  type MillingType,
} from '../../types/milling';
import { PaymentStatusBadge } from '../procurements/PaymentStatusBadge';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';
import { OwnershipTypeBadge } from './MillingBadges';

interface MillingBatchFormModalProps {
  open: boolean;
  mode: 'create' | 'edit';
  activeFarmers: Farmer[];
  initialBatch?: MillingBatch | null;
  onClose: () => void;
  onSaved: (batch: MillingBatch, mode: 'create' | 'edit') => void;
}

export function MillingBatchFormModal({
  open,
  mode,
  activeFarmers,
  initialBatch,
  onClose,
  onSaved,
}: MillingBatchFormModalProps) {
  const [values, setValues] = useState<MillingBatchFormValues>(createEmptyMillingForm);
  const [fieldErrors, setFieldErrors] = useState<MillingBatchFormErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [farmerProcurements, setFarmerProcurements] = useState<Procurement[]>([]);
  const [loadingProcurements, setLoadingProcurements] = useState(false);
  const [remainingWeight, setRemainingWeight] = useState<number | null>(null);
  const [loadingRemaining, setLoadingRemaining] = useState(false);

  useEffect(() => {
    if (!open) return;
    if (mode === 'edit' && initialBatch) {
      setValues(millingBatchToFormValues(initialBatch));
    } else {
      setValues(createEmptyMillingForm());
    }
    setFieldErrors({});
    setFormError(null);
    setSubmitting(false);
    setFarmerProcurements([]);
    setRemainingWeight(null);
  }, [open, mode, initialBatch]);

  // Load procurements for selected farmer when milling type is DIRECT_PROCUREMENT
  useEffect(() => {
    if (!open || values.millingType !== 'DIRECT_PROCUREMENT' || !values.farmerId) {
      setFarmerProcurements([]);
      return;
    }

    const controller = new AbortController();
    setLoadingProcurements(true);
    getProcurementsByFarmer(values.farmerId, controller.signal)
      .then((rows) => {
        if (!controller.signal.aborted) {
          setFarmerProcurements(rows);
        }
      })
      .catch((err) => {
        if (!axios.isCancel(err) && !controller.signal.aborted) {
          setFarmerProcurements([]);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoadingProcurements(false);
      });

    return () => controller.abort();
  }, [open, values.millingType, values.farmerId]);

  // Calculate remaining weight for the selected procurement (excluding current batch when editing)
  useEffect(() => {
    if (!open || values.millingType !== 'DIRECT_PROCUREMENT' || !values.procurementId) {
      setRemainingWeight(null);
      return;
    }

    const proc = farmerProcurements.find((p) => String(p.id) === values.procurementId);
    if (!proc) {
      setRemainingWeight(null);
      return;
    }

    const controller = new AbortController();
    setLoadingRemaining(true);
    getMillingBatchesByProcurement(proc.id, controller.signal)
      .then((batches) => {
        if (controller.signal.aborted) return;
        const alreadyUsed = batches
          .filter((b) => !(mode === 'edit' && initialBatch && b.id === initialBatch.id))
          .reduce((sum, b) => sum + Number(b.inputPaddyWeight || 0), 0);
        const rem = Math.max(0, Math.round((Number(proc.netWeight) - alreadyUsed + Number.EPSILON) * 1000) / 1000);
        setRemainingWeight(rem);
      })
      .catch(() => {
        if (!controller.signal.aborted) setRemainingWeight(null);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoadingRemaining(false);
      });

    return () => controller.abort();
  }, [open, values.millingType, values.procurementId, farmerProcurements, mode, initialBatch]);

  const preview = useMemo(() => calculateMillingPreview(values), [values]);

  const initialFarmerInactive = useMemo(() => {
    if (mode !== 'edit' || !initialBatch) return false;
    return !activeFarmers.some((f) => f.id === initialBatch.farmerId);
  }, [mode, initialBatch, activeFarmers]);

  function handleChange(field: keyof MillingBatchFormValues, value: string) {
    setValues((prev) => {
      const next = { ...prev, [field]: value };
      if (field === 'farmerId' && value !== prev.farmerId) {
        next.procurementId = '';
      }
      if (field === 'millingType' && value === 'CUSTOM_MILLING') {
        next.procurementId = '';
      }
      return next;
    });
    if (fieldErrors[field]) {
      setFieldErrors((prev) => ({ ...prev, [field]: undefined }));
    }
    if (formError) setFormError(null);
  }

  function handleTypeSwitch(type: MillingType) {
    handleChange('millingType', type);
    setFieldErrors((prev) => ({ ...prev, procurementId: undefined, inputPaddyWeight: undefined }));
  }

  function handleProcurementSelect(procurementId: string) {
    handleChange('procurementId', procurementId);
    const chosen = farmerProcurements.find((p) => String(p.id) === procurementId);
    if (chosen && !values.paddyVariety.trim()) {
      setValues((prev) => ({ ...prev, procurementId, paddyVariety: chosen.paddyVariety }));
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) return;

    setFormError(null);
    const errors = validateMillingForm(values, remainingWeight);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    const payload = normalizeMillingPayload(values);
    setSubmitting(true);
    try {
      const saved =
        mode === 'edit' && initialBatch
          ? await updateMillingBatch(initialBatch.id, payload)
          : await createMillingBatch(payload);
      onSaved(saved, mode);
    } catch (err) {
      const normalized = normalizeApiError(err);
      if (normalized.fieldErrors) {
        setFieldErrors((prev) => ({
          ...prev,
          ...(normalized.fieldErrors as MillingBatchFormErrors),
        }));
      }
      setFormError(normalized.message);
    } finally {
      setSubmitting(false);
    }
  }

  const formId = 'milling-batch-form';

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="lg"
      disableClose={submitting}
      title={mode === 'edit' ? 'Edit Milling Batch' : 'Record Milling Batch'}
      subtitle={
        mode === 'edit' && initialBatch
          ? `Updating ${initialBatch.batchCode}. Total output, loss, charge, balance, and status are recalculated by the server.`
          : 'Choose Direct Procurement (mill-owned output) or Custom Milling (farmer-owned output with milling fee).'
      }
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button type="submit" form={formId} variant="primary" size="md" isLoading={submitting}>
            {mode === 'edit' ? 'Save Changes' : 'Create Batch'}
          </Button>
        </>
      }
    >
      <form id={formId} onSubmit={handleSubmit} className="space-y-5" noValidate>
        {formError && <Alert variant="error" title="Could not save milling batch">{formError}</Alert>}

        {initialFarmerInactive && initialBatch && (
          <Alert variant="warning" title="Linked farmer is inactive">
            {initialBatch.farmerName} is currently inactive. The backend requires an active farmer
            to update a milling batch—reactivate the farmer first or select another active farmer.
          </Alert>
        )}

        {/* Milling Type Selector */}
        <div className="space-y-1.5">
          <span className="block text-xs font-semibold tracking-wide text-ink-secondary">
            Milling Type <span className="text-danger">*</span>
          </span>
          <div className="grid gap-3 sm:grid-cols-2">
            {(
              [
                {
                  type: 'DIRECT_PROCUREMENT',
                  title: 'Direct Procurement',
                  desc: 'Linked to a procurement lot · Mill owns output',
                },
                {
                  type: 'CUSTOM_MILLING',
                  title: 'Custom Milling',
                  desc: 'Farmer-supplied paddy · Farmer owns output · Fee charged',
                },
              ] as const
            ).map((option) => {
              const selected = values.millingType === option.type;
              return (
                <button
                  key={option.type}
                  type="button"
                  disabled={submitting}
                  onClick={() => handleTypeSwitch(option.type)}
                  className={[
                    'cursor-pointer rounded-xl border p-3.5 text-left transition-all',
                    selected
                      ? 'border-brand bg-brand-soft ring-2 ring-brand/15'
                      : 'border-line-strong bg-white hover:border-[#b7bfb5]',
                    'disabled:cursor-not-allowed disabled:opacity-60',
                  ].join(' ')}
                >
                  <p className="text-sm font-semibold text-ink">{option.title}</p>
                  <p className="mt-0.5 text-xs text-ink-muted">{option.desc}</p>
                </button>
              );
            })}
          </div>
        </div>

        {/* Source Information */}
        <div className="grid gap-4 sm:grid-cols-2">
          <div className="space-y-1.5 sm:col-span-2">
            <label
              htmlFor="milling-farmer"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Farmer <span className="text-danger">*</span>
            </label>
            <select
              id="milling-farmer"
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
              {initialFarmerInactive && initialBatch && (
                <option value={String(initialBatch.farmerId)}>
                  {initialBatch.farmerName} (Inactive)
                </option>
              )}
              {activeFarmers.map((f) => (
                <option key={f.id} value={String(f.id)}>
                  {f.fullName} — {f.farmerCode}
                  {f.phoneNumber ? ` (${f.phoneNumber})` : ''}
                </option>
              ))}
            </select>
            {fieldErrors.farmerId && (
              <p className="text-xs font-medium text-danger">{fieldErrors.farmerId}</p>
            )}
          </div>

          {values.millingType === 'DIRECT_PROCUREMENT' && (
            <div className="space-y-1.5 sm:col-span-2">
              <label
                htmlFor="milling-procurement"
                className="block text-xs font-semibold tracking-wide text-ink-secondary"
              >
                Source Procurement Lot <span className="text-danger">*</span>
              </label>
              <select
                id="milling-procurement"
                value={values.procurementId}
                onChange={(e) => handleProcurementSelect(e.target.value)}
                disabled={submitting || !values.farmerId || loadingProcurements}
                className={[
                  'block h-10.5 w-full rounded-lg border bg-white px-3.5 text-sm text-ink',
                  'transition-all duration-150 focus:outline-none focus:ring-2',
                  fieldErrors.procurementId
                    ? 'border-red-300 focus:border-red-500 focus:ring-red-200'
                    : 'border-line-strong hover:border-[#b7bfb5] focus:border-brand focus:ring-brand/15',
                  'disabled:cursor-not-allowed disabled:bg-canvas disabled:text-ink-muted',
                ].join(' ')}
              >
                <option value="">
                  {!values.farmerId
                    ? 'Select a farmer first…'
                    : loadingProcurements
                      ? 'Loading procurements…'
                      : farmerProcurements.length === 0
                        ? 'No active procurements found for this farmer'
                        : 'Select a procurement lot…'}
                </option>
                {farmerProcurements.map((p) => (
                  <option key={p.id} value={String(p.id)}>
                    {p.procurementCode} · {p.paddyVariety} · Net {formatWeight(p.netWeight)} (
                    {p.procurementDate})
                  </option>
                ))}
              </select>
              {fieldErrors.procurementId ? (
                <p className="text-xs font-medium text-danger">{fieldErrors.procurementId}</p>
              ) : values.procurementId ? (
                <p className="text-xs text-ink-muted">
                  {loadingRemaining
                    ? 'Checking remaining unmilled paddy weight…'
                    : remainingWeight !== null
                      ? `Available remaining weight on this procurement: ${formatWeight(remainingWeight)}`
                      : null}
                </p>
              ) : null}
            </div>
          )}

          <Input
            label="Milling Date *"
            type="date"
            value={values.millingDate}
            onChange={(e) => handleChange('millingDate', e.target.value)}
            error={fieldErrors.millingDate}
            leftIcon={<Calendar className="h-4 w-4" />}
            disabled={submitting}
            required
          />

          <div className="space-y-1.5">
            <Input
              label="Paddy Variety *"
              type="text"
              placeholder="e.g. BPT-5204, Sona Masoori"
              list="milling-paddy-varieties"
              maxLength={100}
              value={values.paddyVariety}
              onChange={(e) => handleChange('paddyVariety', e.target.value)}
              error={fieldErrors.paddyVariety}
              leftIcon={<Wheat className="h-4 w-4" />}
              disabled={submitting}
              required
            />
            <datalist id="milling-paddy-varieties">
              {COMMON_PADDY_VARIETIES.map((v) => (
                <option key={v} value={v} />
              ))}
            </datalist>
          </div>
        </div>

        {/* Input & Output Weights */}
        <div className="space-y-4 rounded-xl border border-line bg-surface-subtle p-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2 text-xs font-semibold tracking-wider text-ink-secondary uppercase">
              <Scale className="h-3.5 w-3.5 text-brand" />
              <span>Input & Output Weights (kg)</span>
            </div>
            <OwnershipTypeBadge ownership={preview.ownershipType} />
          </div>

          <Input
            label="Input Paddy Weight (kg) *"
            type="number"
            inputMode="decimal"
            step="0.001"
            min="0.001"
            placeholder="0.000"
            value={values.inputPaddyWeight}
            onChange={(e) => handleChange('inputPaddyWeight', e.target.value)}
            error={fieldErrors.inputPaddyWeight}
            disabled={submitting}
            required
          />

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Input
              label="Head Rice (kg) *"
              type="number"
              inputMode="decimal"
              step="0.001"
              min="0"
              value={values.headRiceWeight}
              onChange={(e) => handleChange('headRiceWeight', e.target.value)}
              error={fieldErrors.headRiceWeight}
              disabled={submitting}
              required
            />
            <Input
              label="Broken Rice (kg) *"
              type="number"
              inputMode="decimal"
              step="0.001"
              min="0"
              value={values.brokenRiceWeight}
              onChange={(e) => handleChange('brokenRiceWeight', e.target.value)}
              error={fieldErrors.brokenRiceWeight}
              disabled={submitting}
              required
            />
            <Input
              label="Rice Bran (kg) *"
              type="number"
              inputMode="decimal"
              step="0.001"
              min="0"
              value={values.branWeight}
              onChange={(e) => handleChange('branWeight', e.target.value)}
              error={fieldErrors.branWeight}
              disabled={submitting}
              required
            />
            <Input
              label="Rice Husk (kg) *"
              type="number"
              inputMode="decimal"
              step="0.001"
              min="0"
              value={values.huskWeight}
              onChange={(e) => handleChange('huskWeight', e.target.value)}
              error={fieldErrors.huskWeight}
              disabled={submitting}
              required
            />
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <Input
              label="Milling Charge / kg (INR)"
              type="number"
              inputMode="decimal"
              step="0.01"
              min="0"
              hint={
                values.millingType === 'DIRECT_PROCUREMENT'
                  ? 'Typically 0 for mill-owned paddy.'
                  : 'Fee charged per kg of input paddy.'
              }
              value={values.millingChargePerKg}
              onChange={(e) => handleChange('millingChargePerKg', e.target.value)}
              error={fieldErrors.millingChargePerKg}
              leftIcon={<IndianRupee className="h-4 w-4" />}
              disabled={submitting}
            />
            <Input
              label="Paid Amount (INR)"
              type="number"
              inputMode="decimal"
              step="0.01"
              min="0"
              hint="Optional; leave 0 if unpaid."
              value={values.paidAmount}
              onChange={(e) => handleChange('paidAmount', e.target.value)}
              error={fieldErrors.paidAmount}
              leftIcon={<IndianRupee className="h-4 w-4" />}
              disabled={submitting}
            />
          </div>

          {/* Live formula preview */}
          <div className="grid grid-cols-2 gap-3 rounded-lg border border-line bg-white p-3 sm:grid-cols-5">
            <div>
              <p className="text-[11px] font-medium text-ink-muted">Total Output</p>
              <p className="mt-0.5 tabular-nums text-sm font-bold text-ink">
                {formatWeight(preview.totalOutputWeight)}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-medium text-ink-muted">Loss / Variance</p>
              <p
                className={`mt-0.5 tabular-nums text-sm font-bold ${
                  preview.processingLossWeight < 0 ? 'text-danger' : 'text-ink'
                }`}
              >
                {formatWeight(preview.processingLossWeight)}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-medium text-ink-muted">Yield %</p>
              <p className="mt-0.5 tabular-nums text-sm font-bold text-brand">
                {formatPercent(preview.yieldPercent)}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-medium text-ink-muted">Total Charge</p>
              <p className="mt-0.5 tabular-nums text-sm font-bold text-ink">
                {formatCurrency(preview.totalMillingCharge)}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-medium text-ink-muted">Payment Status</p>
              <div className="mt-0.5">
                <PaymentStatusBadge status={preview.paymentStatus} />
              </div>
            </div>
          </div>
          <p className="text-[11px] text-ink-muted">
            Preview mirrors backend formulas; final calculations are always enforced by the server.
          </p>
        </div>

        <div className="space-y-1.5">
          <label
            htmlFor="milling-notes"
            className="block text-xs font-semibold tracking-wide text-ink-secondary"
          >
            Notes
          </label>
          <textarea
            id="milling-notes"
            rows={2}
            maxLength={500}
            placeholder="Optional moisture notes, shift operator remarks, or quality feedback…"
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
