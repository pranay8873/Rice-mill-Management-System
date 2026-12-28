import { useEffect, useState, type FormEvent } from 'react';
import { createCustomer, updateCustomer } from '../../api/customerApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import {
  CUSTOMER_TYPES,
  CUSTOMER_TYPE_LABELS,
  createEmptyCustomerForm,
  customerToFormValues,
  normalizeCustomerPayload,
  validateCustomerForm,
  type Customer,
  type CustomerFormErrors,
  type CustomerFormValues,
  type CustomerType,
} from '../../types/customer';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

interface CustomerFormModalProps {
  open: boolean;
  mode: 'create' | 'edit';
  customer: Customer | null;
  onClose: () => void;
  onSaved: (customer: Customer, mode: 'create' | 'edit') => void;
}

const selectClasses =
  'block h-10.5 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink transition-all duration-150 hover:border-[#b7bfb5] focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

export function CustomerFormModal({
  open,
  mode,
  customer,
  onClose,
  onSaved,
}: CustomerFormModalProps) {
  const [values, setValues] = useState<CustomerFormValues>(createEmptyCustomerForm);
  const [errors, setErrors] = useState<CustomerFormErrors>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open) return;
    if (mode === 'edit' && customer) {
      setValues(customerToFormValues(customer));
    } else {
      setValues(createEmptyCustomerForm());
    }
    setErrors({});
    setServerError(null);
    setSubmitting(false);
  }, [open, mode, customer]);

  function setField<K extends keyof CustomerFormValues>(field: K, value: CustomerFormValues[K]) {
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
    const clientErrors = validateCustomerForm(values, mode);
    if (Object.keys(clientErrors).length > 0) {
      setErrors(clientErrors);
      return;
    }

    const payload = normalizeCustomerPayload(values, mode);
    setSubmitting(true);
    try {
      const saved =
        mode === 'edit' && customer
          ? await updateCustomer(customer.id, payload)
          : await createCustomer(payload);
      onSaved(saved, mode);
    } catch (err) {
      const normalized = normalizeApiError(err);
      setServerError(normalized.message);
      if (normalized.fieldErrors) {
        const mapped: CustomerFormErrors = {};
        for (const [key, msg] of Object.entries(normalized.fieldErrors)) {
          mapped[key as keyof CustomerFormValues] = msg;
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
      size="lg"
      disableClose={submitting}
      title={mode === 'create' ? 'Register Customer' : 'Edit Customer'}
      subtitle={
        mode === 'create'
          ? 'Customer code (CUSTxxxxxx) is generated automatically by the server.'
          : `Updating ${customer?.customerCode ?? ''}. Customer code, status, and outstanding balance are server-managed.`
      }
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="customer-form"
            variant="primary"
            size="md"
            isLoading={submitting}
          >
            {mode === 'create' ? 'Register Customer' : 'Save Changes'}
          </Button>
        </>
      }
    >
      <form id="customer-form" onSubmit={(e) => void handleSubmit(e)} className="space-y-4">
        {serverError && <Alert variant="error">{serverError}</Alert>}

        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Customer Name *"
            placeholder="e.g. Sri Lakshmi Traders"
            value={values.customerName}
            onChange={(e) => setField('customerName', e.target.value)}
            error={errors.customerName}
            maxLength={100}
            autoFocus
          />

          <div className="space-y-1.5">
            <label
              htmlFor="customer-type"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Customer Type *
            </label>
            <select
              id="customer-type"
              value={values.customerType}
              onChange={(e) => setField('customerType', e.target.value as CustomerType)}
              className={selectClasses}
            >
              {CUSTOMER_TYPES.map((type) => (
                <option key={type} value={type}>
                  {CUSTOMER_TYPE_LABELS[type]}
                </option>
              ))}
            </select>
            {errors.customerType && (
              <p className="text-xs font-medium text-danger">{errors.customerType}</p>
            )}
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Phone Number *"
            placeholder="e.g. 9876543210"
            value={values.phoneNumber}
            onChange={(e) => setField('phoneNumber', e.target.value)}
            error={errors.phoneNumber}
            maxLength={15}
            hint="Unique contact number (7–15 chars)."
          />

          <Input
            label="Alternate Phone (optional)"
            placeholder="e.g. 9876500000"
            value={values.alternatePhoneNumber}
            onChange={(e) => setField('alternatePhoneNumber', e.target.value)}
            error={errors.alternatePhoneNumber}
            maxLength={15}
          />
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Email (optional)"
            type="email"
            placeholder="billing@example.com"
            value={values.email}
            onChange={(e) => setField('email', e.target.value)}
            error={errors.email}
            maxLength={100}
          />

          <Input
            label="GST Number / GSTIN (optional)"
            placeholder="e.g. 29ABCDE1234F1Z5"
            value={values.gstNumber}
            onChange={(e) => setField('gstNumber', e.target.value.toUpperCase())}
            error={errors.gstNumber}
            maxLength={15}
            hint="Must be unique if provided (15-character GSTIN)."
          />
        </div>

        <Input
          label="Street Address (optional)"
          placeholder="Building, street, or market yard"
          value={values.address}
          onChange={(e) => setField('address', e.target.value)}
          error={errors.address}
          maxLength={200}
        />

        <div className="grid gap-4 sm:grid-cols-3">
          <Input
            label="City"
            placeholder="e.g. Hyderabad"
            value={values.city}
            onChange={(e) => setField('city', e.target.value)}
            error={errors.city}
            maxLength={50}
          />
          <Input
            label="State"
            placeholder="e.g. Telangana"
            value={values.state}
            onChange={(e) => setField('state', e.target.value)}
            error={errors.state}
            maxLength={50}
          />
          <Input
            label="Pincode"
            placeholder="e.g. 500001"
            value={values.pincode}
            onChange={(e) => setField('pincode', e.target.value)}
            error={errors.pincode}
            maxLength={6}
          />
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          {mode === 'create' ? (
            <Input
              label="Credit Limit (INR)"
              type="number"
              step="0.01"
              min="0"
              placeholder="0.00"
              value={values.creditLimit}
              onChange={(e) => setField('creditLimit', e.target.value)}
              error={errors.creditLimit}
              hint="Maximum allowed outstanding credit. Defaults to ₹0.00."
            />
          ) : (
            <div className="space-y-1.5">
              <span className="block text-xs font-semibold tracking-wide text-ink-secondary">
                Credit Limit (Read-only on edit)
              </span>
              <div className="flex h-10.5 items-center rounded-lg border border-line bg-canvas px-3.5 text-sm font-semibold tabular-nums text-ink">
                {formatCurrency(customer?.creditLimit ?? 0)}
              </div>
              <p className="text-xs text-ink-muted">
                Backend <code className="font-mono text-[11px]">CustomerMapper.updateEntity</code>{' '}
                does not currently persist credit limit changes on PUT.
              </p>
            </div>
          )}

          {mode === 'edit' && (
            <div className="space-y-1.5">
              <span className="block text-xs font-semibold tracking-wide text-ink-secondary">
                Outstanding Balance (Server-managed)
              </span>
              <div className="flex h-10.5 items-center rounded-lg border border-line bg-canvas px-3.5 text-sm font-semibold tabular-nums text-ink">
                {formatCurrency(customer?.outstandingBalance ?? 0)}
              </div>
              <p className="text-xs text-ink-muted">
                Updated automatically through Sales Orders and payments.
              </p>
            </div>
          )}
        </div>

        <div className="space-y-1.5">
          <label
            htmlFor="customer-notes"
            className="block text-xs font-semibold tracking-wide text-ink-secondary"
          >
            Notes (optional)
          </label>
          <textarea
            id="customer-notes"
            rows={3}
            maxLength={500}
            placeholder="Delivery preferences, payment terms, or remarks"
            value={values.notes}
            onChange={(e) => setField('notes', e.target.value)}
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
              <span className="text-ink-muted">Max 500 characters.</span>
            )}
            <span className="tabular-nums text-ink-muted">{values.notes.length}/500</span>
          </div>
        </div>
      </form>
    </Modal>
  );
}
