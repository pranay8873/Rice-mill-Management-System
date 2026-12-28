import { useEffect, useState, type FormEvent } from 'react';
import {
  AlertTriangle,
  ArrowDownLeft,
  ArrowRight,
  ArrowUpRight,
  SlidersHorizontal,
} from 'lucide-react';
import {
  addInventoryStock,
  adjustInventoryStock,
  reduceInventoryStock,
} from '../../api/inventoryApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import {
  REFERENCE_TYPES,
  REFERENCE_TYPE_LABELS,
  UNIT_SHORT_LABELS,
  formatStockQuantity,
  previewResultingStock,
  validateStockOperationForm,
  type InventoryItem,
  type ReferenceType,
  type StockOperationFormErrors,
  type StockOperationFormValues,
  type StockOperationMode,
  type StockUpdateResult,
} from '../../types/inventory';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

interface StockOperationModalProps {
  open: boolean;
  item: InventoryItem | null;
  initialMode?: StockOperationMode;
  onClose: () => void;
  onCompleted: (result: StockUpdateResult, mode: StockOperationMode) => void;
}

const selectClasses =
  'block h-10.5 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink transition-all duration-150 hover:border-[#b7bfb5] focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

const MODE_META: Record<
  StockOperationMode,
  { label: string; buttonLabel: string; description: string }
> = {
  STOCK_IN: {
    label: 'Stock In',
    buttonLabel: 'Record Stock In',
    description: 'Increase stock with a positive movement. Cannot exceed maximum stock level.',
  },
  STOCK_OUT: {
    label: 'Stock Out',
    buttonLabel: 'Record Stock Out',
    description: 'Reduce stock with a positive movement. Cannot drop below zero.',
  },
  ADJUSTMENT: {
    label: 'Adjustment',
    buttonLabel: 'Confirm Adjustment',
    description:
      'Set stock to a physically counted quantity. Difference is recorded as an audited ADJUSTMENT transaction.',
  },
};

export function StockOperationModal({
  open,
  item,
  initialMode = 'STOCK_IN',
  onClose,
  onCompleted,
}: StockOperationModalProps) {
  const [mode, setMode] = useState<StockOperationMode>(initialMode);
  const [values, setValues] = useState<StockOperationFormValues>({
    quantity: '',
    unitCost: '',
    referenceType: 'MANUAL',
    referenceId: '',
    notes: '',
  });
  const [errors, setErrors] = useState<StockOperationFormErrors>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [confirmStep, setConfirmStep] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open || !item) return;
    setMode(initialMode);
    setValues({
      quantity: initialMode === 'ADJUSTMENT' ? String(item.currentStock ?? 0) : '',
      unitCost: '',
      referenceType: 'MANUAL',
      referenceId: '',
      notes: '',
    });
    setErrors({});
    setServerError(null);
    setConfirmStep(false);
    setSubmitting(false);
  }, [open, item, initialMode]);

  if (!item) return null;

  const currentStock = Number(item.currentStock ?? 0);
  const maxStock = Number(item.maximumStockLevel ?? 0);
  const unitShort = UNIT_SHORT_LABELS[item.unitOfMeasurement] ?? item.unitOfMeasurement;
  const preview = previewResultingStock(currentStock, values.quantity, mode);
  const effectiveUnitCost =
    values.unitCost.trim() !== '' && Number.isFinite(Number.parseFloat(values.unitCost))
      ? Number.parseFloat(values.unitCost)
      : Number(item.unitCost ?? 0);
  const absDelta = Math.abs(preview.delta);
  const movementValue = absDelta * effectiveUnitCost;
  const exceedsMaxOnAdjust =
    mode === 'ADJUSTMENT' && preview.valid && maxStock > 0 && preview.resultingStock > maxStock;

  function switchMode(nextMode: StockOperationMode) {
    if (submitting || !item) return;
    setMode(nextMode);
    setConfirmStep(false);
    setErrors({});
    setServerError(null);
    setValues((prev) => ({
      ...prev,
      quantity: nextMode === 'ADJUSTMENT' ? String(item.currentStock ?? 0) : '',
      referenceType: nextMode === 'ADJUSTMENT' ? 'ADJUSTMENT' : 'MANUAL',
      referenceId: '',
    }));
  }

  function handleFieldChange<K extends keyof StockOperationFormValues>(
    field: K,
    value: StockOperationFormValues[K],
  ) {
    setValues((prev) => ({ ...prev, [field]: value }));
    setConfirmStep(false);
    setErrors((prev) => {
      if (!prev[field]) return prev;
      const next = { ...prev };
      delete next[field];
      return next;
    });
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (!item || submitting) return;

    setServerError(null);
    const clientErrors = validateStockOperationForm(values, mode, item);
    if (Object.keys(clientErrors).length > 0) {
      setErrors(clientErrors);
      setConfirmStep(false);
      return;
    }

    if (!confirmStep) {
      setConfirmStep(true);
      return;
    }

    void executeOperation();
  }

  async function executeOperation() {
    if (!item || submitting) return;
    setSubmitting(true);
    setServerError(null);

    const parsedQty = Number.parseFloat(values.quantity.trim());
    const parsedCost =
      values.unitCost.trim() !== '' ? Number.parseFloat(values.unitCost.trim()) : undefined;
    const trimmedNotes = values.notes.trim();

    try {
      let result: StockUpdateResult;
      if (mode === 'ADJUSTMENT') {
        result = await adjustInventoryStock(item.id, {
          newQuantity: parsedQty,
          reason: trimmedNotes,
          ...(parsedCost !== undefined ? { unitCost: parsedCost } : {}),
        });
      } else {
        const payload = {
          quantity: parsedQty,
          ...(parsedCost !== undefined ? { unitCost: parsedCost } : {}),
          referenceType: values.referenceType,
          ...(values.referenceId.trim()
            ? { referenceId: Number.parseInt(values.referenceId.trim(), 10) }
            : {}),
          ...(trimmedNotes ? { notes: trimmedNotes } : {}),
        };
        result =
          mode === 'STOCK_IN'
            ? await addInventoryStock(item.id, payload)
            : await reduceInventoryStock(item.id, payload);
      }

      onCompleted(result, mode);
    } catch (err) {
      const normalized = normalizeApiError(err);
      setServerError(normalized.message);
      setConfirmStep(false);
      if (normalized.fieldErrors) {
        const mapped: StockOperationFormErrors = {};
        for (const [k, msg] of Object.entries(normalized.fieldErrors)) {
          if (k === 'newQuantity') mapped.quantity = msg;
          else if (k === 'reason') mapped.notes = msg;
          else mapped[k as keyof StockOperationFormValues] = msg;
        }
        setErrors((prev) => ({ ...prev, ...mapped }));
      }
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
      title={`${MODE_META[mode].label} — ${item.itemName}`}
      subtitle={`${item.itemCode} · Current stock: ${formatStockQuantity(currentStock, item.unitOfMeasurement)}`}
      footer={
        <>
          {confirmStep ? (
            <>
              <Button
                variant="outline"
                size="md"
                onClick={() => setConfirmStep(false)}
                disabled={submitting}
              >
                Back to Edit
              </Button>
              <Button
                variant={mode === 'STOCK_OUT' ? 'danger' : 'primary'}
                size="md"
                onClick={() => void executeOperation()}
                isLoading={submitting}
              >
                Confirm & Apply Movement
              </Button>
            </>
          ) : (
            <>
              <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
                Cancel
              </Button>
              <Button
                type="submit"
                form="stock-operation-form"
                variant={mode === 'STOCK_OUT' ? 'danger' : 'primary'}
                size="md"
              >
                Review {MODE_META[mode].label}
              </Button>
            </>
          )}
        </>
      }
    >
      <div className="space-y-4">
        {/* Mode Switcher */}
        <div className="grid grid-cols-3 gap-1.5 rounded-xl border border-line bg-canvas p-1">
          {(['STOCK_IN', 'STOCK_OUT', 'ADJUSTMENT'] as StockOperationMode[]).map((tab) => {
            const active = mode === tab;
            const Icon =
              tab === 'STOCK_IN'
                ? ArrowDownLeft
                : tab === 'STOCK_OUT'
                  ? ArrowUpRight
                  : SlidersHorizontal;
            return (
              <button
                key={tab}
                type="button"
                onClick={() => switchMode(tab)}
                disabled={submitting}
                className={[
                  'inline-flex cursor-pointer items-center justify-center gap-1.5 rounded-lg px-2 py-2 text-xs font-semibold transition-all',
                  active
                    ? 'bg-white text-ink shadow-xs'
                    : 'text-ink-muted hover:text-ink',
                ].join(' ')}
              >
                <Icon className="h-3.5 w-3.5" />
                {MODE_META[tab].label}
              </button>
            );
          })}
        </div>

        <p className="text-xs leading-relaxed text-ink-secondary">{MODE_META[mode].description}</p>

        {serverError && <Alert variant="error">{serverError}</Alert>}

        {/* Live Stock Preview Card */}
        <div className="rounded-xl border border-line bg-surface-subtle p-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                Current Stock
              </p>
              <p className="mt-0.5 tabular-nums text-lg font-bold text-ink">
                {formatStockQuantity(currentStock, item.unitOfMeasurement)}
              </p>
            </div>
            <ArrowRight className="h-4 w-4 text-ink-muted" />
            <div className="text-right">
              <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                Expected Resulting Stock
              </p>
              <p
                className={`mt-0.5 tabular-nums text-lg font-bold ${
                  !preview.valid
                    ? 'text-ink-muted'
                    : preview.delta > 0
                      ? 'text-success'
                      : preview.delta < 0
                        ? 'text-danger'
                        : 'text-ink'
                }`}
              >
                {preview.valid
                  ? formatStockQuantity(preview.resultingStock, item.unitOfMeasurement)
                  : '—'}
              </p>
            </div>
          </div>

          {preview.valid && (
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-line pt-2.5 text-xs">
              <span className="text-ink-muted">
                Delta:{' '}
                <strong
                  className={`tabular-nums ${
                    preview.delta > 0 ? 'text-success' : 'text-danger'
                  }`}
                >
                  {preview.delta > 0 ? '+' : ''}
                  {formatStockQuantity(preview.delta, item.unitOfMeasurement)}
                </strong>
              </span>
              <span className="tabular-nums text-ink-muted">
                Est. movement value: <strong className="text-ink">{formatCurrency(movementValue)}</strong>
              </span>
            </div>
          )}
        </div>

        {exceedsMaxOnAdjust && (
          <Alert variant="warning" title="Exceeds configured maximum stock level">
            <span className="inline-flex items-center gap-1">
              <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
              Physical count ({formatStockQuantity(preview.resultingStock, item.unitOfMeasurement)})
              is above max level ({formatStockQuantity(maxStock, item.unitOfMeasurement)}). The
              backend allows adjustments above max because physical counts are authoritative.
            </span>
          </Alert>
        )}

        {confirmStep ? (
          <Alert
            variant={mode === 'STOCK_OUT' ? 'warning' : 'info'}
            title={`Confirm ${MODE_META[mode].label}`}
          >
            <div className="space-y-1.5 text-xs">
              <p>
                <strong>Item:</strong> {item.itemName} ({item.itemCode})
              </p>
              <p>
                <strong>Change:</strong> {formatStockQuantity(currentStock, item.unitOfMeasurement)}{' '}
                → {formatStockQuantity(preview.resultingStock, item.unitOfMeasurement)} (
                {preview.delta > 0 ? '+' : ''}
                {formatStockQuantity(preview.delta, item.unitOfMeasurement)})
              </p>
              <p>
                <strong>Valuation rate:</strong> {formatCurrency(effectiveUnitCost)} / {unitShort}
              </p>
              {mode !== 'ADJUSTMENT' && (
                <p>
                  <strong>Reference:</strong> {REFERENCE_TYPE_LABELS[values.referenceType]}
                  {values.referenceId.trim() ? ` #${values.referenceId.trim()}` : ''}
                </p>
              )}
              {values.notes.trim() && (
                <p>
                  <strong>{mode === 'ADJUSTMENT' ? 'Reason' : 'Notes'}:</strong>{' '}
                  {values.notes.trim()}
                </p>
              )}
            </div>
          </Alert>
        ) : (
          <form id="stock-operation-form" onSubmit={handleSubmit} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <Input
                label={
                  mode === 'ADJUSTMENT'
                    ? `New Counted Quantity (${unitShort}) *`
                    : `Quantity (${unitShort}) *`
                }
                type="number"
                step="0.001"
                min={mode === 'ADJUSTMENT' ? '0' : '0.001'}
                placeholder={mode === 'ADJUSTMENT' ? String(currentStock) : '0.000'}
                value={values.quantity}
                onChange={(e) => handleFieldChange('quantity', e.target.value)}
                error={errors.quantity}
                hint={
                  mode === 'STOCK_IN'
                    ? `Max capacity: ${formatStockQuantity(maxStock, item.unitOfMeasurement)}`
                    : mode === 'STOCK_OUT'
                      ? `Available: ${formatStockQuantity(currentStock, item.unitOfMeasurement)}`
                      : 'Enter the physically verified stock level.'
                }
                autoFocus
              />

              <Input
                label="Unit Cost Override (INR)"
                type="number"
                step="0.01"
                min="0"
                placeholder={`Default: ${Number(item.unitCost ?? 0).toFixed(2)}`}
                value={values.unitCost}
                onChange={(e) => handleFieldChange('unitCost', e.target.value)}
                error={errors.unitCost}
                hint="Optional. Leave blank to use item's current rate."
              />
            </div>

            {mode !== 'ADJUSTMENT' && (
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <label
                    htmlFor="stock-ref-type"
                    className="block text-xs font-semibold tracking-wide text-ink-secondary"
                  >
                    Reference Type
                  </label>
                  <select
                    id="stock-ref-type"
                    value={values.referenceType}
                    onChange={(e) =>
                      handleFieldChange('referenceType', e.target.value as ReferenceType)
                    }
                    className={selectClasses}
                  >
                    {REFERENCE_TYPES.filter((r) => r !== 'MILLING').map((ref) => (
                      <option key={ref} value={ref}>
                        {REFERENCE_TYPE_LABELS[ref]}
                      </option>
                    ))}
                  </select>
                </div>

                <Input
                  label="Reference ID (optional)"
                  type="number"
                  min="1"
                  step="1"
                  placeholder="e.g. 42"
                  value={values.referenceId}
                  onChange={(e) => handleFieldChange('referenceId', e.target.value)}
                  error={errors.referenceId}
                  hint="Source document ID if applicable."
                />
              </div>
            )}

            <div className="space-y-1.5">
              <label
                htmlFor="stock-notes"
                className="block text-xs font-semibold tracking-wide text-ink-secondary"
              >
                {mode === 'ADJUSTMENT' ? 'Adjustment Reason *' : 'Notes (optional)'}
              </label>
              <textarea
                id="stock-notes"
                rows={3}
                maxLength={500}
                placeholder={
                  mode === 'ADJUSTMENT'
                    ? 'Required: explain the variance (e.g. Physical warehouse count on 27 Dec)'
                    : 'Optional movement remarks'
                }
                value={values.notes}
                onChange={(e) => handleFieldChange('notes', e.target.value)}
                className={[
                  'block w-full rounded-lg border bg-white px-3.5 py-2.5 text-sm text-ink placeholder:text-ink-muted/75 transition-all focus:outline-none focus:ring-2',
                  errors.notes
                    ? 'border-red-300 focus:border-red-500 focus:ring-red-200'
                    : 'border-line-strong hover:border-[#b7bfb5] focus:border-brand focus:ring-brand/15',
                ].join(' ')}
              />
              <div className="flex items-center justify-between text-xs">
                {errors.notes ? (
                  <p className="font-medium text-danger">{errors.notes}</p>
                ) : (
                  <span className="text-ink-muted">
                    {mode === 'ADJUSTMENT' ? 'Mandatory for audit trail.' : 'Max 500 characters.'}
                  </span>
                )}
                <span className="tabular-nums text-ink-muted">{values.notes.length}/500</span>
              </div>
            </div>
          </form>
        )}
      </div>
    </Modal>
  );
}
