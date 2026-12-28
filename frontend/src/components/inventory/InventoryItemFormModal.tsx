import { useEffect, useState, type FormEvent } from 'react';
import { createInventoryItem, updateInventoryItem } from '../../api/inventoryApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import {
  INVENTORY_CATEGORIES,
  INVENTORY_CATEGORY_LABELS,
  MILLING_LINKED_CATEGORIES,
  UNIT_LABELS,
  UNIT_OF_MEASUREMENT_OPTIONS,
  createEmptyInventoryItemForm,
  formatStockQuantity,
  inventoryItemToFormValues,
  isWeightBasedUnit,
  normalizeInventoryItemPayload,
  validateInventoryItemForm,
  type InventoryCategory,
  type InventoryItem,
  type InventoryItemFormErrors,
  type InventoryItemFormValues,
  type UnitOfMeasurement,
} from '../../types/inventory';
import { OWNERSHIP_TYPE_LABELS, type OwnershipType } from '../../types/milling';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

interface InventoryItemFormModalProps {
  open: boolean;
  mode: 'create' | 'edit';
  item: InventoryItem | null;
  onClose: () => void;
  onSaved: (item: InventoryItem, mode: 'create' | 'edit') => void;
}

const selectClasses =
  'block h-10.5 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink transition-all duration-150 hover:border-[#b7bfb5] focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15 disabled:cursor-not-allowed disabled:bg-canvas disabled:text-ink-muted';

export function InventoryItemFormModal({
  open,
  mode,
  item,
  onClose,
  onSaved,
}: InventoryItemFormModalProps) {
  const [values, setValues] = useState<InventoryItemFormValues>(createEmptyInventoryItemForm);
  const [errors, setErrors] = useState<InventoryItemFormErrors>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open) return;
    if (mode === 'edit' && item) {
      setValues(inventoryItemToFormValues(item));
    } else {
      setValues(createEmptyInventoryItemForm());
    }
    setErrors({});
    setServerError(null);
    setSubmitting(false);
  }, [open, mode, item]);

  function setField<K extends keyof InventoryItemFormValues>(
    field: K,
    value: InventoryItemFormValues[K],
  ) {
    setValues((prev) => ({ ...prev, [field]: value }));
    setErrors((prev) => {
      if (!prev[field]) return prev;
      const next = { ...prev };
      delete next[field];
      return next;
    });
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (submitting) return;

    setServerError(null);
    const clientErrors = validateInventoryItemForm(values, mode);
    if (Object.keys(clientErrors).length > 0) {
      setErrors(clientErrors);
      return;
    }

    const payload = normalizeInventoryItemPayload(values, mode);
    setSubmitting(true);
    try {
      const saved =
        mode === 'edit' && item
          ? await updateInventoryItem(item.id, payload)
          : await createInventoryItem(payload);
      onSaved(saved, mode);
    } catch (err) {
      const normalized = normalizeApiError(err);
      setServerError(normalized.message);
      if (normalized.fieldErrors) {
        const mapped: InventoryItemFormErrors = {};
        for (const [key, msg] of Object.entries(normalized.fieldErrors)) {
          mapped[key as keyof InventoryItemFormValues] = msg;
        }
        setErrors((prev) => ({ ...prev, ...mapped }));
      }
    } finally {
      setSubmitting(false);
    }
  }

  const isMillingCategory = MILLING_LINKED_CATEGORIES.has(values.category);
  const showNonWeightWarning = isMillingCategory && !isWeightBasedUnit(values.unitOfMeasurement);

  const previewStock =
    mode === 'create'
      ? Number.parseFloat(values.openingStock || '0') || 0
      : Number(item?.currentStock ?? 0);
  const previewCost = Number.parseFloat(values.unitCost || '0') || 0;
  const previewValue = previewStock * previewCost;

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="lg"
      disableClose={submitting}
      title={mode === 'create' ? 'Create Inventory Item' : 'Edit Inventory Item'}
      subtitle={
        mode === 'create'
          ? 'Register a new stock-keeping unit. Opening stock creates an initial STOCK_IN ledger entry.'
          : `Updating ${item?.itemCode ?? ''}. Current stock can only change via Stock In, Stock Out, or Adjustment.`
      }
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="inventory-item-form"
            variant="primary"
            size="md"
            isLoading={submitting}
          >
            {mode === 'create' ? 'Create Item' : 'Save Changes'}
          </Button>
        </>
      }
    >
      <form id="inventory-item-form" onSubmit={(e) => void handleSubmit(e)} className="space-y-4">
        {serverError && <Alert variant="error">{serverError}</Alert>}

        {showNonWeightWarning && (
          <Alert variant="warning" title="Milling compatibility note">
            {INVENTORY_CATEGORY_LABELS[values.category]} receives automatic milling output postings,
            which require a weight-based unit (<strong>KG</strong> or <strong>QUINTAL</strong>).
          </Alert>
        )}

        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Item Code (optional)"
            placeholder="Auto-generated e.g. ITM000001"
            value={values.itemCode}
            onChange={(e) => setField('itemCode', e.target.value)}
            error={errors.itemCode}
            hint="Leave blank to auto-generate sequentially. Automatically uppercased."
            maxLength={30}
          />
          <Input
            label="Item Name *"
            placeholder="e.g. Sona Masoori Head Rice"
            value={values.itemName}
            onChange={(e) => setField('itemName', e.target.value)}
            error={errors.itemName}
            maxLength={150}
            autoFocus
          />
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <div className="space-y-1.5">
            <label
              htmlFor="inv-category"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Category *
            </label>
            <select
              id="inv-category"
              value={values.category}
              onChange={(e) => setField('category', e.target.value as InventoryCategory)}
              className={selectClasses}
            >
              {INVENTORY_CATEGORIES.map((cat) => (
                <option key={cat} value={cat}>
                  {INVENTORY_CATEGORY_LABELS[cat]}
                  {MILLING_LINKED_CATEGORIES.has(cat) ? ' (Milling Output)' : ''}
                </option>
              ))}
            </select>
            {errors.category && <p className="text-xs font-medium text-danger">{errors.category}</p>}
          </div>

          <div className="space-y-1.5">
            <label
              htmlFor="inv-unit"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Unit of Measurement *
            </label>
            <select
              id="inv-unit"
              value={values.unitOfMeasurement}
              onChange={(e) => setField('unitOfMeasurement', e.target.value as UnitOfMeasurement)}
              className={selectClasses}
            >
              {UNIT_OF_MEASUREMENT_OPTIONS.map((unit) => (
                <option key={unit} value={unit}>
                  {UNIT_LABELS[unit]}
                </option>
              ))}
            </select>
            {errors.unitOfMeasurement && (
              <p className="text-xs font-medium text-danger">{errors.unitOfMeasurement}</p>
            )}
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <div className="space-y-1.5">
            <label
              htmlFor="inv-ownership"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Ownership Type
            </label>
            <select
              id="inv-ownership"
              value={values.ownershipType}
              onChange={(e) =>
                setField('ownershipType', e.target.value as '' | OwnershipType)
              }
              className={selectClasses}
            >
              {mode === 'edit' && (
                <option value="">Keep current (not returned by GET API)</option>
              )}
              <option value="MILL_OWNED">{OWNERSHIP_TYPE_LABELS.MILL_OWNED}</option>
              <option value="FARMER_OWNED">{OWNERSHIP_TYPE_LABELS.FARMER_OWNED}</option>
            </select>
            <p className="text-xs text-ink-muted">
              {mode === 'edit'
                ? 'Select a value only if you want to overwrite ownership.'
                : 'Defaults to Mill Owned if omitted. Backend GET responses do not expose this field yet.'}
            </p>
            {errors.ownershipType && (
              <p className="text-xs font-medium text-danger">{errors.ownershipType}</p>
            )}
          </div>

          <Input
            label="Unit Cost (INR) *"
            type="number"
            step="0.01"
            min="0"
            placeholder="0.00"
            value={values.unitCost}
            onChange={(e) => setField('unitCost', e.target.value)}
            error={errors.unitCost}
            hint="Valuation rate per unit in INR."
          />
        </div>

        <div className="grid gap-4 sm:grid-cols-3">
          {mode === 'create' ? (
            <Input
              label="Opening Stock"
              type="number"
              step="0.001"
              min="0"
              placeholder="0"
              value={values.openingStock}
              onChange={(e) => setField('openingStock', e.target.value)}
              error={errors.openingStock}
              hint="Recorded as STOCK_IN."
            />
          ) : (
            <div className="space-y-1.5">
              <span className="block text-xs font-semibold tracking-wide text-ink-secondary">
                Current Stock (Read-only)
              </span>
              <div className="flex h-10.5 items-center rounded-lg border border-line bg-canvas px-3.5 text-sm font-semibold tabular-nums text-ink">
                {formatStockQuantity(item?.currentStock, item?.unitOfMeasurement)}
              </div>
              <p className="text-xs text-ink-muted">Updated only via ledger ops.</p>
            </div>
          )}

          <Input
            label="Minimum Stock Level *"
            type="number"
            step="0.001"
            min="0"
            placeholder="0"
            value={values.minimumStockLevel}
            onChange={(e) => setField('minimumStockLevel', e.target.value)}
            error={errors.minimumStockLevel}
            hint="Reorder alert threshold."
          />

          <Input
            label="Maximum Stock Level *"
            type="number"
            step="0.001"
            min="0.001"
            placeholder="1000"
            value={values.maximumStockLevel}
            onChange={(e) => setField('maximumStockLevel', e.target.value)}
            error={errors.maximumStockLevel}
            hint="Cap for manual Stock In."
          />
        </div>

        {/* Live valuation preview */}
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-line bg-surface-subtle px-4 py-3 text-xs">
          <span className="text-ink-muted">
            Estimated stock value ({formatStockQuantity(previewStock, values.unitOfMeasurement)} ×{' '}
            {formatCurrency(previewCost)})
          </span>
          <span className="tabular-nums text-sm font-bold text-ink">
            {formatCurrency(previewValue)}
          </span>
        </div>
      </form>
    </Modal>
  );
}
