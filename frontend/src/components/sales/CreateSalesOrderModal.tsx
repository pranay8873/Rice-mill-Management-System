import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { AlertTriangle, Plus, Trash2 } from 'lucide-react';
import { getActiveCustomers } from '../../api/customerApi';
import { getAllInventoryItems } from '../../api/inventoryApi';
import { createSalesOrder } from '../../api/salesApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import type { Customer } from '../../types/customer';
import { formatStockQuantity, type InventoryItem } from '../../types/inventory';
import {
  calculateSalesOrderPreview,
  createEmptyOrderItemRow,
  createEmptySalesOrderForm,
  filterSellableInventoryItems,
  todayIsoDate,
  validateExpectedDeliveryDate,
  type SalesOrder,
  type SalesOrderFormValues,
  type SalesOrderItemFormRow,
} from '../../types/sales';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

interface CreateSalesOrderModalProps {
  open: boolean;
  onClose: () => void;
  onCreated: (order: SalesOrder) => void;
}

const selectClasses =
  'block h-10.5 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink transition-all hover:border-[#b7bfb5] focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

export function CreateSalesOrderModal({
  open,
  onClose,
  onCreated,
}: CreateSalesOrderModalProps) {
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [inventoryItems, setInventoryItems] = useState<InventoryItem[]>([]);
  const [inventoryLoadError, setInventoryLoadError] = useState<string | null>(null);
  const [loadingLookups, setLoadingLookups] = useState(false);

  const [values, setValues] = useState<SalesOrderFormValues>(createEmptySalesOrderForm);
  const [deliveryDateError, setDeliveryDateError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [reviewStep, setReviewStep] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const minDeliveryDate = todayIsoDate();

  useEffect(() => {
    if (!open) return;
    setValues(createEmptySalesOrderForm());
    setDeliveryDateError(null);
    setInventoryLoadError(null);
    setError(null);
    setReviewStep(false);
    setSubmitting(false);

    const controller = new AbortController();
    setLoadingLookups(true);
    Promise.all([
      getActiveCustomers(controller.signal).catch(() => []),
      getAllInventoryItems(controller.signal).catch((err) => {
        if (!controller.signal.aborted) {
          setInventoryLoadError(normalizeApiError(err).message);
        }
        return [] as InventoryItem[];
      }),
    ])
      .then(([custRows, itemRows]) => {
        if (controller.signal.aborted) return;
        setCustomers(custRows);
        setInventoryItems(itemRows);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoadingLookups(false);
      });

    return () => controller.abort();
  }, [open]);

  const { sellableItems, ownershipUnavailable, excludedCounts } = useMemo(
    () => filterSellableInventoryItems(inventoryItems),
    [inventoryItems],
  );

  const itemById = useMemo(() => {
    const map = new Map<number, InventoryItem>();
    for (const item of sellableItems) map.set(item.id, item);
    return map;
  }, [sellableItems]);

  const selectedCustomer = useMemo(() => {
    const id = Number.parseInt(values.customerId, 10);
    return Number.isFinite(id) ? customers.find((c) => c.id === id) ?? null : null;
  }, [customers, values.customerId]);

  const preview = useMemo(() => calculateSalesOrderPreview(values), [values]);

  const customerCreditLimit = selectedCustomer ? Number(selectedCustomer.creditLimit ?? 0) : 0;
  const customerOutstanding = selectedCustomer
    ? Number(selectedCustomer.outstandingBalance ?? 0)
    : 0;
  const customerAvailableCredit =
    customerCreditLimit > 0 ? customerCreditLimit - customerOutstanding : null;
  const exceedsCreditLimit =
    customerAvailableCredit !== null && preview.totalAmount > customerAvailableCredit;

  function updateRow(rowId: string, patch: Partial<SalesOrderItemFormRow>) {
    setValues((prev) => ({
      ...prev,
      items: prev.items.map((r) => (r.rowId === rowId ? { ...r, ...patch } : r)),
    }));
    setReviewStep(false);
    setError(null);
  }

  function addRow() {
    setValues((prev) => ({ ...prev, items: [...prev.items, createEmptyOrderItemRow()] }));
    setReviewStep(false);
  }

  function removeRow(rowId: string) {
    setValues((prev) => ({
      ...prev,
      items: prev.items.length > 1 ? prev.items.filter((r) => r.rowId !== rowId) : prev.items,
    }));
    setReviewStep(false);
  }

  function validate(): string | null {
    if (!values.customerId) return 'Please select an active customer.';
    if (!values.orderDate) return 'Order date is required.';
    const dateErr = validateExpectedDeliveryDate(values.deliveryDate, { today: minDeliveryDate });
    if (dateErr) {
      setDeliveryDateError(dateErr);
      return dateErr;
    }
    setDeliveryDateError(null);

    if (sellableItems.length === 0) {
      return ownershipUnavailable
        ? 'Cannot create order: inventory API did not return ownershipType, so MILL_OWNED products cannot be verified.'
        : 'No active MILL_OWNED inventory items are available for sale.';
    }

    if (values.items.length === 0) return 'Add at least one order item.';

    for (let i = 0; i < values.items.length; i++) {
      const row = values.items[i];
      const label = `Row ${i + 1}`;
      const selectedItemId = Number.parseInt(row.inventoryItemId, 10);
      if (!row.inventoryItemId || !itemById.has(selectedItemId)) {
        return `${label}: select an eligible active MILL_OWNED inventory item.`;
      }
      const qty = Number.parseFloat(row.quantity);
      // Backend SalesOrderItemRequestDTO @DecimalMin(value = "0.01", inclusive = false)
      if (!Number.isFinite(qty) || qty <= 0.01) {
        return `${label}: quantity must be greater than 0.01.`;
      }
      const price = Number.parseFloat(row.unitPrice);
      if (!Number.isFinite(price) || price < 0) {
        return `${label}: unit price must be zero or greater.`;
      }
      const disc = row.discountAmount.trim() ? Number.parseFloat(row.discountAmount) : 0;
      if (!Number.isFinite(disc) || disc < 0) {
        return `${label}: discount must be zero or greater.`;
      }
      const tax = row.taxAmount.trim() ? Number.parseFloat(row.taxAmount) : 0;
      if (!Number.isFinite(tax) || tax < 0) {
        return `${label}: tax must be zero or greater.`;
      }
    }

    const orderDisc = values.discountAmount.trim() ? Number.parseFloat(values.discountAmount) : 0;
    if (!Number.isFinite(orderDisc) || orderDisc < 0) {
      return 'Order-level discount must be zero or greater.';
    }
    if (values.notes.trim().length > 500) {
      return 'Notes must not exceed 500 characters.';
    }
    return null;
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (submitting) return;
    const validationError = validate();
    if (validationError) {
      setError(validationError);
      setReviewStep(false);
      return;
    }
    setError(null);
    if (!reviewStep) {
      setReviewStep(true);
      return;
    }
    void executeCreate();
  }

  async function executeCreate() {
    if (submitting) return;
    setSubmitting(true);
    setError(null);

    try {
      const created = await createSalesOrder({
        customerId: Number.parseInt(values.customerId, 10),
        orderDate: values.orderDate,
        ...(values.deliveryDate.trim() ? { deliveryDate: values.deliveryDate.trim() } : {}),
        discountAmount: values.discountAmount.trim()
          ? Number.parseFloat(values.discountAmount.trim())
          : 0,
        ...(values.notes.trim() ? { notes: values.notes.trim() } : {}),
        items: values.items.map((r) => ({
          inventoryItemId: Number.parseInt(r.inventoryItemId, 10),
          quantity: Number.parseFloat(r.quantity.trim()),
          unitPrice: Number.parseFloat(r.unitPrice.trim()),
          discountAmount: r.discountAmount.trim() ? Number.parseFloat(r.discountAmount.trim()) : 0,
          taxAmount: r.taxAmount.trim() ? Number.parseFloat(r.taxAmount.trim()) : 0,
        })),
      });
      onCreated(created);
    } catch (err) {
      setError(normalizeApiError(err).message);
      setReviewStep(false);
    } finally {
      setSubmitting(false);
    }
  }

  // Flag any line item where quantity exceeds current on-hand stock (warning — draft does not deduct)
  const stockWarnings = useMemo(() => {
    const warnings: string[] = [];
    values.items.forEach((row, idx) => {
      const itemId = Number.parseInt(row.inventoryItemId, 10);
      const qty = Number.parseFloat(row.quantity);
      const item = itemById.get(itemId);
      if (item && Number.isFinite(qty) && qty > Number(item.currentStock ?? 0)) {
        warnings.push(
          `Row ${idx + 1} (${item.itemName}): requested ${formatStockQuantity(qty, item.unitOfMeasurement)} exceeds available ${formatStockQuantity(item.currentStock, item.unitOfMeasurement)}.`,
        );
      }
    });
    return warnings;
  }, [values.items, itemById]);

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="lg"
      disableClose={submitting}
      title="Create Sales Order (Draft)"
      subtitle="Draft orders do not deduct stock or reserve credit until confirmed."
      footer={
        reviewStep ? (
          <>
            <Button
              variant="outline"
              size="md"
              onClick={() => setReviewStep(false)}
              disabled={submitting}
            >
              Back to Edit
            </Button>
            <Button
              variant="primary"
              size="md"
              onClick={() => void executeCreate()}
              isLoading={submitting}
            >
              Create Draft Order ({formatCurrency(preview.totalAmount)})
            </Button>
          </>
        ) : (
          <>
            <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
              Cancel
            </Button>
            <Button
              type="submit"
              form="create-sales-order-form"
              variant="primary"
              size="md"
              disabled={loadingLookups || sellableItems.length === 0 || Boolean(deliveryDateError)}
            >
              Preview Order
            </Button>
          </>
        )
      }
    >
      <div className="space-y-4">
        {error && <Alert variant="error">{error}</Alert>}

        {inventoryLoadError && (
          <Alert variant="error" title="Could not load inventory items">
            {inventoryLoadError}
          </Alert>
        )}

        {!loadingLookups && !inventoryLoadError && ownershipUnavailable && (
          <Alert variant="warning" title="Ownership verification unavailable from backend">
            The backend response for <code className="font-mono text-[11px]">GET /api/v1/inventory/items</code>{' '}
            (<code className="font-mono text-[11px]">InventoryItemResponseDTO</code>) does not
            currently include <code className="font-mono text-[11px]">ownershipType</code>. Only
            active <strong>MILL_OWNED</strong> items are permitted for sale, so items are not
            assumed to be sellable until the backend exposes ownership information.
          </Alert>
        )}

        {!loadingLookups && !inventoryLoadError && !ownershipUnavailable && sellableItems.length === 0 && (
          <Alert variant="warning" title="No eligible products available">
            There are no active <strong>MILL_OWNED</strong> inventory items available to sell
            {excludedCounts.farmerOwned > 0 || excludedCounts.inactive > 0 || excludedCounts.unknownOwnership > 0
              ? ` (excluded: ${excludedCounts.farmerOwned} farmer-owned, ${excludedCounts.inactive} inactive, ${excludedCounts.unknownOwnership} unknown/unsupported ownership).`
              : '.'}
          </Alert>
        )}

        {!loadingLookups && !inventoryLoadError && sellableItems.length > 0 && (
          <Alert variant="info">
            Showing only active <strong>MILL_OWNED</strong> inventory items eligible for sale
            {excludedCounts.farmerOwned + excludedCounts.inactive + excludedCounts.unknownOwnership > 0
              ? ` (${excludedCounts.farmerOwned} farmer-owned, ${excludedCounts.inactive} inactive, and ${excludedCounts.unknownOwnership} unknown/unsupported excluded).`
              : '.'}
          </Alert>
        )}

        {reviewStep ? (
          <div className="space-y-4">
            <div className="grid gap-3 rounded-xl border border-line bg-surface-subtle p-4 text-xs sm:grid-cols-3">
              <div>
                <p className="text-ink-muted">Customer</p>
                <p className="mt-0.5 font-semibold text-ink">
                  {selectedCustomer?.customerName ?? '—'}
                </p>
                <p className="font-mono text-[11px] text-ink-muted">
                  {selectedCustomer?.customerCode}
                </p>
              </div>
              <div>
                <p className="text-ink-muted">Order Date</p>
                <p className="mt-0.5 font-semibold text-ink">{values.orderDate}</p>
              </div>
              <div>
                <p className="text-ink-muted">Delivery Date</p>
                <p className="mt-0.5 font-semibold text-ink">{values.deliveryDate || 'Not set'}</p>
              </div>
            </div>

            <div className="overflow-x-auto rounded-xl border border-line">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-line bg-surface-subtle text-[11px] font-semibold text-ink-muted uppercase">
                  <tr>
                    <th className="px-3.5 py-2.5">Item</th>
                    <th className="px-3 py-2.5 text-right">Qty</th>
                    <th className="px-3 py-2.5 text-right">Unit Price</th>
                    <th className="px-3 py-2.5 text-right">Discount</th>
                    <th className="px-3 py-2.5 text-right">Tax</th>
                    <th className="px-3.5 py-2.5 text-right">Line Total</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {values.items.map((row, idx) => {
                    const item = itemById.get(Number.parseInt(row.inventoryItemId, 10));
                    const line = preview.lines[idx];
                    return (
                      <tr key={row.rowId}>
                        <td className="px-3.5 py-2.5 font-medium text-ink">
                          {item?.itemName ?? `Item #${row.inventoryItemId}`}
                        </td>
                        <td className="px-3 py-2.5 text-right tabular-nums">
                          {formatStockQuantity(Number.parseFloat(row.quantity), item?.unitOfMeasurement)}
                        </td>
                        <td className="px-3 py-2.5 text-right tabular-nums">
                          {formatCurrency(Number.parseFloat(row.unitPrice))}
                        </td>
                        <td className="px-3 py-2.5 text-right tabular-nums text-danger">
                          -{formatCurrency(line.discount)}
                        </td>
                        <td className="px-3 py-2.5 text-right tabular-nums">
                          {formatCurrency(line.tax)}
                        </td>
                        <td className="px-3.5 py-2.5 text-right font-semibold tabular-nums text-ink">
                          {formatCurrency(line.lineTotal)}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            {stockWarnings.length > 0 && (
              <Alert variant="warning" title="Stock availability warning (checked again on Confirm)">
                <ul className="list-disc space-y-0.5 pl-4 text-xs">
                  {stockWarnings.map((w, i) => (
                    <li key={i}>{w}</li>
                  ))}
                </ul>
              </Alert>
            )}

            {exceedsCreditLimit && (
              <Alert variant="warning" title="Exceeds customer available credit">
                Order total ({formatCurrency(preview.totalAmount)}) exceeds available credit (
                {formatCurrency(customerAvailableCredit)}). Draft creation is allowed, but
                confirmation will be blocked unless paid first.
              </Alert>
            )}

            <div className="space-y-1.5 rounded-xl border border-line bg-surface-subtle p-4 text-xs">
              <div className="flex justify-between">
                <span className="text-ink-muted">Subtotal</span>
                <span className="tabular-nums font-medium">{formatCurrency(preview.subtotal)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-muted">
                  Total Discount (Items {formatCurrency(preview.totalItemDiscounts)} + Order{' '}
                  {formatCurrency(preview.orderDiscount)})
                </span>
                <span className="tabular-nums font-medium text-danger">
                  -{formatCurrency(preview.totalDiscount)}
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-ink-muted">Total Tax</span>
                <span className="tabular-nums font-medium">{formatCurrency(preview.totalTax)}</span>
              </div>
              <div className="flex justify-between border-t border-line pt-2 text-sm font-bold text-ink">
                <span>Order Total</span>
                <span className="tabular-nums">{formatCurrency(preview.totalAmount)}</span>
              </div>
            </div>
          </div>
        ) : (
          <form id="create-sales-order-form" onSubmit={handleSubmit} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-3">
              <div className="space-y-1.5 sm:col-span-2">
                <label
                  htmlFor="so-customer"
                  className="block text-xs font-semibold tracking-wide text-ink-secondary"
                >
                  Customer *
                </label>
                <select
                  id="so-customer"
                  value={values.customerId}
                  onChange={(e) => {
                    setValues((prev) => ({ ...prev, customerId: e.target.value }));
                    setError(null);
                  }}
                  className={selectClasses}
                  disabled={loadingLookups}
                >
                  <option value="">
                    {loadingLookups ? 'Loading active customers…' : 'Select a customer'}
                  </option>
                  {customers.map((c) => (
                    <option key={c.id} value={String(c.id)}>
                      {c.customerName} ({c.customerCode}) · {c.customerType}
                    </option>
                  ))}
                </select>
                {selectedCustomer && (
                  <p className="text-[11px] text-ink-muted">
                    Credit limit: <strong>{formatCurrency(customerCreditLimit)}</strong> ·
                    Outstanding: <strong>{formatCurrency(customerOutstanding)}</strong>
                    {customerAvailableCredit !== null && (
                      <>
                        {' '}
                        · Available:{' '}
                        <strong
                          className={
                            customerAvailableCredit < 0 ? 'text-danger' : 'text-success'
                          }
                        >
                          {formatCurrency(customerAvailableCredit)}
                        </strong>
                      </>
                    )}
                  </p>
                )}
              </div>

              <Input
                label="Order Date *"
                type="date"
                value={values.orderDate}
                onChange={(e) => setValues((prev) => ({ ...prev, orderDate: e.target.value }))}
              />
            </div>

            {/* Line Items */}
            <div className="space-y-2.5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold tracking-wide text-ink-secondary">
                  Order Line Items *
                </span>
                <Button variant="outline" size="sm" onClick={addRow}>
                  <Plus className="h-3.5 w-3.5" />
                  Add Item
                </Button>
              </div>

              <div className="space-y-3">
                {values.items.map((row, idx) => {
                  const selectedItem = itemById.get(Number.parseInt(row.inventoryItemId, 10));
                  const line = preview.lines[idx];
                  const overStock =
                    selectedItem &&
                    Number.parseFloat(row.quantity) > Number(selectedItem.currentStock ?? 0);

                  return (
                    <div
                      key={row.rowId}
                      className="space-y-3 rounded-xl border border-line bg-surface-subtle p-3.5"
                    >
                      <div className="flex items-start gap-2">
                        <div className="flex-1 space-y-1">
                          <select
                            aria-label={`Item for row ${idx + 1}`}
                            value={row.inventoryItemId}
                            onChange={(e) => {
                              const picked = itemById.get(Number.parseInt(e.target.value, 10));
                              updateRow(row.rowId, {
                                inventoryItemId: e.target.value,
                                unitPrice:
                                  !row.unitPrice && picked
                                    ? String(Number(picked.unitCost ?? 0))
                                    : row.unitPrice,
                              });
                            }}
                            disabled={loadingLookups || sellableItems.length === 0}
                            className={selectClasses}
                          >
                            <option value="">
                              {loadingLookups
                                ? 'Loading items…'
                                : ownershipUnavailable
                                  ? 'Unavailable (ownershipType missing from API)'
                                  : sellableItems.length === 0
                                    ? 'No eligible MILL_OWNED items available'
                                    : 'Select MILL_OWNED item…'}
                            </option>
                            {sellableItems.map((it) => (
                              <option key={it.id} value={String(it.id)}>
                                {it.itemName} ({it.itemCode}) — Stock:{' '}
                                {formatStockQuantity(it.currentStock, it.unitOfMeasurement)}
                              </option>
                            ))}
                          </select>
                          {selectedItem && (
                            <p
                              className={`text-[11px] ${
                                overStock ? 'font-medium text-warning' : 'text-ink-muted'
                              }`}
                            >
                              {overStock && (
                                <AlertTriangle className="mr-1 inline h-3 w-3 align-text-bottom" />
                              )}
                              Available:{' '}
                              <strong>
                                {formatStockQuantity(
                                  selectedItem.currentStock,
                                  selectedItem.unitOfMeasurement,
                                )}
                              </strong>{' '}
                              · Unit cost ref: {formatCurrency(selectedItem.unitCost)}
                            </p>
                          )}
                        </div>
                        {values.items.length > 1 && (
                          <button
                            type="button"
                            onClick={() => removeRow(row.rowId)}
                            className="mt-2 cursor-pointer rounded-lg p-1.5 text-ink-muted hover:bg-danger-soft hover:text-danger"
                            title="Remove line item"
                          >
                            <Trash2 className="h-4 w-4" />
                          </button>
                        )}
                      </div>

                      <div className="grid gap-3 sm:grid-cols-4">
                        <Input
                          label="Quantity *"
                          type="number"
                          step="0.001"
                          min="0.02"
                          placeholder="0.000"
                          value={row.quantity}
                          onChange={(e) => updateRow(row.rowId, { quantity: e.target.value })}
                        />
                        <Input
                          label="Unit Price (INR) *"
                          type="number"
                          step="0.01"
                          min="0"
                          placeholder="0.00"
                          value={row.unitPrice}
                          onChange={(e) => updateRow(row.rowId, { unitPrice: e.target.value })}
                        />
                        <Input
                          label="Item Discount (INR)"
                          type="number"
                          step="0.01"
                          min="0"
                          value={row.discountAmount}
                          onChange={(e) => updateRow(row.rowId, { discountAmount: e.target.value })}
                        />
                        <Input
                          label="Item Tax (INR)"
                          type="number"
                          step="0.01"
                          min="0"
                          value={row.taxAmount}
                          onChange={(e) => updateRow(row.rowId, { taxAmount: e.target.value })}
                        />
                      </div>

                      <div className="flex justify-end text-xs">
                        <span className="text-ink-muted">
                          Line total:{' '}
                          <strong className="tabular-nums text-ink">
                            {formatCurrency(line.lineTotal)}
                          </strong>
                        </span>
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <Input
                label="Expected Delivery Date"
                type="date"
                min={minDeliveryDate}
                value={values.deliveryDate}
                error={deliveryDateError ?? undefined}
                hint={`Must be ${minDeliveryDate} or later (optional).`}
                onChange={(e) => {
                  const next = e.target.value;
                  setValues((prev) => ({ ...prev, deliveryDate: next }));
                  setDeliveryDateError(
                    validateExpectedDeliveryDate(next, { today: minDeliveryDate }),
                  );
                  setReviewStep(false);
                  setError(null);
                }}
              />
              <Input
                label="Order-Level Discount (INR)"
                type="number"
                step="0.01"
                min="0"
                value={values.discountAmount}
                onChange={(e) =>
                  setValues((prev) => ({ ...prev, discountAmount: e.target.value }))
                }
                hint="Added on top of item-level discounts."
              />
            </div>

            <div className="space-y-1.5">
              <label
                htmlFor="so-notes"
                className="block text-xs font-semibold tracking-wide text-ink-secondary"
              >
                Notes (optional)
              </label>
              <textarea
                id="so-notes"
                rows={2}
                maxLength={500}
                placeholder="Delivery instructions or order remarks"
                value={values.notes}
                onChange={(e) => setValues((prev) => ({ ...prev, notes: e.target.value }))}
                className="block w-full rounded-lg border border-line-strong bg-white px-3.5 py-2 text-sm text-ink placeholder:text-ink-muted/75 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
              />
            </div>

            {/* Live Order Summary */}
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-line bg-surface-subtle px-4 py-3 text-xs">
              <div className="flex flex-wrap gap-x-4 gap-y-1 text-ink-muted">
                <span>
                  Subtotal: <strong className="tabular-nums text-ink">{formatCurrency(preview.subtotal)}</strong>
                </span>
                <span>
                  Discount: <strong className="tabular-nums text-danger">-{formatCurrency(preview.totalDiscount)}</strong>
                </span>
                <span>
                  Tax: <strong className="tabular-nums text-ink">{formatCurrency(preview.totalTax)}</strong>
                </span>
              </div>
              <span className="tabular-nums text-sm font-bold text-ink">
                Total: {formatCurrency(preview.totalAmount)}
              </span>
            </div>
          </form>
        )}
      </div>
    </Modal>
  );
}
