import { useEffect, useState, type FormEvent } from 'react';
import { createExpense, updateExpense } from '../../api/accountingApi';
import { normalizeApiError } from '../../lib/errors';
import {
  EXPENSE_CATEGORIES,
  EXPENSE_CATEGORY_LABELS,
  PAYMENT_METHODS,
  PAYMENT_METHOD_LABELS,
  type Expense,
  type ExpenseCategory,
  type PaymentMethod,
} from '../../types/accounting';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

interface ExpenseFormModalProps {
  open: boolean;
  mode: 'create' | 'edit';
  expense: Expense | null;
  onClose: () => void;
  onSaved: (expense: Expense, mode: 'create' | 'edit') => void;
}

const selectClasses =
  'block h-10.5 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

export function ExpenseFormModal({
  open,
  mode,
  expense,
  onClose,
  onSaved,
}: ExpenseFormModalProps) {
  const [category, setCategory] = useState<ExpenseCategory>('ELECTRICITY');
  const [amount, setAmount] = useState('');
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('CASH');
  const [description, setDescription] = useState('');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open) return;
    if (mode === 'edit' && expense) {
      setCategory(expense.expenseCategory);
      setAmount(String(expense.amount));
      setPaymentMethod(expense.paymentMethod ?? 'CASH');
      setDescription(expense.description ?? '');
      setNotes(expense.notes ?? '');
    } else {
      setCategory('ELECTRICITY');
      setAmount('');
      setPaymentMethod('CASH');
      setDescription('');
      setNotes('');
    }
    setError(null);
    setSubmitting(false);
  }, [open, mode, expense]);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (submitting) return;
    setError(null);

    const parsedAmount = Number.parseFloat(amount.trim());
    if (!Number.isFinite(parsedAmount) || parsedAmount <= 0) {
      setError('Expense amount must be greater than zero.');
      return;
    }

    setSubmitting(true);
    try {
      const params = {
        category,
        amount: Math.round((parsedAmount + Number.EPSILON) * 100) / 100,
        paymentMethod,
        ...(description.trim() ? { description: description.trim() } : {}),
        ...(notes.trim() ? { notes: notes.trim() } : {}),
      };
      const saved =
        mode === 'edit' && expense
          ? await updateExpense(expense.id, params)
          : await createExpense(params);
      onSaved(saved, mode);
    } catch (err) {
      setError(normalizeApiError(err).message);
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
      title={mode === 'create' ? 'Record Expense' : `Edit Expense — ${expense?.expenseNumber ?? ''}`}
      subtitle="Expenses are saved as draft until explicitly posted to the accounting ledger."
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="expense-form"
            variant="primary"
            size="md"
            isLoading={submitting}
          >
            {mode === 'create' ? 'Save Draft Expense' : 'Save Changes'}
          </Button>
        </>
      }
    >
      <form id="expense-form" onSubmit={(e) => void handleSubmit(e)} className="space-y-4">
        {error && <Alert variant="error">{error}</Alert>}

        <div className="grid gap-4 sm:grid-cols-2">
          <div className="space-y-1.5">
            <label
              htmlFor="exp-cat"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Category *
            </label>
            <select
              id="exp-cat"
              value={category}
              onChange={(e) => setCategory(e.target.value as ExpenseCategory)}
              className={selectClasses}
            >
              {EXPENSE_CATEGORIES.map((c) => (
                <option key={c} value={c}>
                  {EXPENSE_CATEGORY_LABELS[c]}
                </option>
              ))}
            </select>
          </div>

          <div className="space-y-1.5">
            <label
              htmlFor="exp-method"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Payment Method
            </label>
            <select
              id="exp-method"
              value={paymentMethod}
              onChange={(e) => setPaymentMethod(e.target.value as PaymentMethod)}
              className={selectClasses}
            >
              {PAYMENT_METHODS.map((m) => (
                <option key={m} value={m}>
                  {PAYMENT_METHOD_LABELS[m]}
                </option>
              ))}
            </select>
          </div>
        </div>

        <Input
          label="Amount (INR) *"
          type="number"
          step="0.01"
          min="0.01"
          placeholder="0.00"
          value={amount}
          onChange={(e) => setAmount(e.target.value)}
          autoFocus
        />

        <Input
          label="Description"
          placeholder="e.g. Monthly mill electricity bill"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          maxLength={500}
        />

        <div className="space-y-1.5">
          <label
            htmlFor="exp-notes"
            className="block text-xs font-semibold tracking-wide text-ink-secondary"
          >
            Notes (optional)
          </label>
          <textarea
            id="exp-notes"
            rows={2}
            maxLength={500}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="block w-full rounded-lg border border-line-strong bg-white px-3.5 py-2 text-sm text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
          />
        </div>
      </form>
    </Modal>
  );
}
